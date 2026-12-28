/*
 * Copyright (c) 2025, WSO2 LLC. (http://www.wso2.org) All Rights Reserved.
 *
 * WSO2 LLC. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.wso2.carbon.apimgt.throttling.siddhi.extension.util.kvstore;

import org.apache.commons.lang.StringUtils;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.wso2.carbon.apimgt.impl.dto.DistributedThrottleConfig;
import org.wso2.carbon.apimgt.impl.dto.RedisConfig;
import org.wso2.carbon.apimgt.throttling.siddhi.extension.util.ThrottlingConstants;
import org.wso2.carbon.apimgt.throttling.siddhi.extension.internal.ServiceReferenceHolder;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;
import redis.clients.jedis.Pipeline;
import redis.clients.jedis.Protocol;
import redis.clients.jedis.Response;
import redis.clients.jedis.exceptions.JedisDataException;
import redis.clients.jedis.exceptions.JedisException;
import redis.clients.jedis.params.SetParams;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Implementation for key-value store client that combines
 * connection management and client operations.
 */
public class JedisKeyValueStoreClient implements KeyValueStoreClient {

    private static final Log log = LogFactory.getLog(JedisKeyValueStoreClient.class);

    // Connection pool
    private static volatile JedisPool jedisPool;

    //key-value store configs
    private static volatile String host = ThrottlingConstants.DEFAULT_HOST;
    private static volatile int port = ThrottlingConstants.DEFAULT_PORT;
    private static volatile String user;
    private static volatile char[] password;
    private static volatile int databaseId;
    private static volatile int connectionTimeout;
    private static volatile int socketTimeout;
    private static volatile boolean sslEnabled;
    private static volatile JedisPoolConfig poolConfig = new JedisPoolConfig();

    // Track the error logging status of syncing with key-value store
    private static final AtomicLong lastErrorLogTimestamp = new AtomicLong(0L);
    private static final long ERROR_LOG_INTERVAL_MS = 30000L; // 30 seconds

    private static void populateKeyValueStoreConfigs() {
        try {
            DistributedThrottleConfig distributedConfig = ServiceReferenceHolder.getInstance()
                    .getAPIManagerConfigurationService()
                    .getAPIManagerConfiguration()
                    .getDistributedThrottleConfig();
            if (distributedConfig != null && distributedConfig.getHost() != null && distributedConfig.getPort() > 0) {
                host = distributedConfig.getHost();
                port = distributedConfig.getPort();
                user = distributedConfig.getUser();
                password = distributedConfig.getPassword();
                databaseId = distributedConfig.getDatabaseId();
                connectionTimeout = distributedConfig.getConnectionTimeout() > 0
                        ? distributedConfig.getConnectionTimeout() : Protocol.DEFAULT_TIMEOUT;
                socketTimeout = distributedConfig.getSocketTimeout() > 0
                        ? distributedConfig.getSocketTimeout() : Protocol.DEFAULT_TIMEOUT;
                sslEnabled = distributedConfig.isSslEnabled();
                poolConfig.setMaxTotal(distributedConfig.getMaxTotal());
                poolConfig.setMaxIdle(distributedConfig.getMaxIdle());
                poolConfig.setMinIdle(distributedConfig.getMinIdle());
                poolConfig.setMaxWaitMillis(distributedConfig.getMaxWaitMillis());
                poolConfig.setBlockWhenExhausted(distributedConfig.isBlockWhenExhausted());
                poolConfig.setTestOnBorrow(distributedConfig.isTestOnBorrow());
                poolConfig.setTestOnReturn(distributedConfig.isTestOnReturn());
                poolConfig.setTestWhileIdle(distributedConfig.isTestWhileIdle());
                poolConfig.setMinEvictableIdleTimeMillis(distributedConfig.getMinEvictableIdleTimeMillis());
                poolConfig.setTimeBetweenEvictionRunsMillis(distributedConfig.getTimeBetweenEvictionRunsMillis());
                poolConfig.setNumTestsPerEvictionRun(distributedConfig.getNumTestsPerEvictionRun());

            } else {
                RedisConfig redisConfig = ServiceReferenceHolder.getInstance()
                        .getAPIManagerConfigurationService()
                        .getAPIManagerConfiguration()
                        .getRedisConfig();
                if (redisConfig != null) {
                    host = redisConfig.getHost();
                    port = redisConfig.getPort();
                    user = redisConfig.getUser();
                    password = redisConfig.getPassword();
                    databaseId = redisConfig.getDatabaseId();
                    connectionTimeout = redisConfig.getConnectionTimeout() > 0
                            ? redisConfig.getConnectionTimeout() : Protocol.DEFAULT_TIMEOUT;
                    socketTimeout = redisConfig.getSocketTimeout() > 0
                            ? redisConfig.getSocketTimeout() : Protocol.DEFAULT_TIMEOUT;
                    sslEnabled = redisConfig.isSslEnabled();
                    poolConfig.setMaxTotal(redisConfig.getMaxTotal());
                    poolConfig.setMaxIdle(redisConfig.getMaxIdle());
                    poolConfig.setMinIdle(redisConfig.getMinIdle());
                    poolConfig.setBlockWhenExhausted(redisConfig.isBlockWhenExhausted());
                    poolConfig.setTestOnBorrow(redisConfig.isTestOnBorrow());
                    poolConfig.setTestOnReturn(redisConfig.isTestOnReturn());
                    poolConfig.setTestWhileIdle(redisConfig.isTestWhileIdle());
                    poolConfig.setMinEvictableIdleTimeMillis(redisConfig.getMinEvictableIdleTimeMillis());
                    poolConfig.setTimeBetweenEvictionRunsMillis(redisConfig.getTimeBetweenEvictionRunsMillis());
                    poolConfig.setNumTestsPerEvictionRun(redisConfig.getNumTestsPerEvictionRun());
                    poolConfig.setMaxWaitMillis(redisConfig.getMaxWaitMillis());
                }
                else {
                    log.warn("Unknown config type provided to createPoolConfig. Using default JedisPoolConfig values.");
                }

            }
        } catch (Exception e) {
            log.warn("Failed to load distributed throttle configuration from API Manager config. Using JedisPool defaults.", e);
        }
    }

    private JedisPool getJedisPool() {
        if (jedisPool == null) {
            synchronized (JedisKeyValueStoreClient.class) {
                if (jedisPool == null) {
                    populateKeyValueStoreConfigs();
                    try {
                        if (StringUtils.isNotEmpty(user) && password != null) {
                            jedisPool = new JedisPool(poolConfig, host, port,
                                    connectionTimeout, socketTimeout,
                                    user, String.valueOf(password), databaseId, null, sslEnabled);
                        } else if (password != null) {
                            jedisPool = new JedisPool(poolConfig, host, port,
                                    connectionTimeout, socketTimeout,
                                    String.valueOf(password), databaseId, null, sslEnabled);
                        } else {
                            jedisPool = new JedisPool(poolConfig, host, port,
                                    connectionTimeout, socketTimeout,
                                    null, databaseId, null, sslEnabled);
                        }
                        return jedisPool;
                    } catch (Exception e) {
                        log.error("Failed to initialize KeyValue JedisPool for server at " + host + ":" + port, e);
                    }
                }
            }
        }
        return jedisPool;
    }

    private Jedis getJedis() {
        JedisPool pool = getJedisPool();
        if (pool != null) {
            try {
                return pool.getResource();
            } catch (JedisException e) {
                long currentTimeMillis = System.currentTimeMillis();
                long prev = lastErrorLogTimestamp.get();
                if (currentTimeMillis - prev > ERROR_LOG_INTERVAL_MS
                        && lastErrorLogTimestamp.compareAndSet(prev, currentTimeMillis)) {
                    log.error("Failed to get Jedis resource from pool. Check whether the server is running and accessible.", e);
                }
                return null;
            }
        }
        long currentTimeMillis = System.currentTimeMillis();
        long prev = lastErrorLogTimestamp.get();
        if (currentTimeMillis - prev > ERROR_LOG_INTERVAL_MS
                && lastErrorLogTimestamp.compareAndSet(prev, currentTimeMillis)) {
            log.error("JedisPool is not initialized. Cannot get Jedis resource.");
        }
        return null;
    }

    private void closeJedis(Jedis jedis) {
        if (jedis != null) {
            try {
                jedis.close();
            } catch (JedisException e) {
                log.error("Error while returning Jedis resource to pool", e);
            }
        }
    }

    @Override
    public void disconnect() {
        try {
            shutdownPool();
        } catch (Exception e) {
            throw new KeyValueStoreException("Error shutting down KeyValue connection pool", e);
        }
    }

    private void shutdownPool() {
        synchronized (JedisKeyValueStoreClient.class) {
            if (jedisPool != null && !jedisPool.isClosed()) {
                try {
                    jedisPool.close();
                } catch (Exception e) {
                    log.error("Error while closing JedisPool", e);
                } finally {
                    jedisPool = null;
                }
            }
        }
    }

    @Override
    public String get(String key) {
        if (key == null) {
            return null;
        }
        Jedis jedis = null;
        try {
            jedis = getJedis();
            if (jedis == null) {
                throw new KeyValueStoreException("Failed to get connection from KeyValue pool for GET operation.");
            }
            return jedis.get(key);
        } catch (JedisException e) {
            throw new KeyValueStoreException("Error during KeyValue GET for key: " + key, e);
        } finally {
            closeJedis(jedis);
        }
    }

    @Override
    public void set(String key, String value) {
        if (key == null) {
            throw new KeyValueStoreException("Key cannot be null for SET operation.");
        }
        Jedis jedis = null;
        try {
            jedis = getJedis();
            if (jedis == null) {
                throw new KeyValueStoreException("Failed to get connection from KeyValue pool for SET operation.");
            }
            jedis.set(key, value);
        } catch (JedisException e) {
            throw new KeyValueStoreException("Error during KeyValue SET for key: " + key, e);
        } finally {
            closeJedis(jedis);
        }
    }

    @Override
    public long incrementBy(String key, long increment) {
        if (key == null) {
            throw new KeyValueStoreException("Key cannot be null for INCREMENT operation.");
        }
        Jedis jedis = null;
        try {
            jedis = getJedis();
            if (jedis == null) {
                throw new KeyValueStoreException("Failed to get connection from KeyValue pool for INCREMENT operation.");
            }
            return jedis.incrBy(key, increment);
        } catch (JedisException e) {
            throw new KeyValueStoreException("Error during KeyValue INCREMENT for key: " + key, e);
        } finally {
            closeJedis(jedis);
        }
    }

    @Override
    public long decrementBy(String key, long decrement) {
        if (key == null) {
            throw new KeyValueStoreException("Key cannot be null for DECREMENT operation.");
        }
        Jedis jedis = null;
        try {
            jedis = getJedis();
            if (jedis == null) {
                throw new KeyValueStoreException("Failed to get connection from KeyValue pool for DECREMENT operation.");
            }
            return jedis.decrBy(key, decrement);
        } catch (JedisException e) {
            throw new KeyValueStoreException("Error during KeyValue DECREMENT for key: " + key, e);
        } finally {
            closeJedis(jedis);
        }
    }

    @Override
    public void setWithExpiry(String key, String value, long ttlMillis) {
        if (key == null) {
            throw new KeyValueStoreException("Key cannot be null for PSETEX operation.");
        }
        Jedis jedis = null;
        try {
            jedis = getJedis();
            if (jedis == null) {
                throw new KeyValueStoreException("Failed to get connection from KeyValue pool for PSETEX operation.");
            }
            jedis.psetex(key, ttlMillis, value);
        } catch (JedisException e) {
            throw new KeyValueStoreException("Error during KeyValue PSETEX for key: " + key, e);
        } finally {
            closeJedis(jedis);
        }
    }

    @Override
    public void expireMillis(String key, long ttlMillis) {
        if (key == null) {
            throw new KeyValueStoreException("Key cannot be null for PEXPIRE operation.");
        }
        Jedis jedis = null;
        try {
            jedis = getJedis();
            if (jedis == null) {
                throw new KeyValueStoreException("Failed to get connection from KeyValue pool for PEXPIRE operation.");
            }
            jedis.pexpire(key, ttlMillis);
        } catch (JedisException e) {
            throw new KeyValueStoreException("Error during KeyValue PEXPIRE for key: " + key, e);
        } finally {
            closeJedis(jedis);
        }
    }

    @Override
    public void delete(String key) {
        if (key == null) {
            throw new KeyValueStoreException("Key cannot be null for DELETE operation.");
        }
        Jedis jedis = null;
        try {
            jedis = getJedis();
            if (jedis == null) {
                throw new KeyValueStoreException("Failed to get connection from KeyValue pool for DELETE operation.");
            }
            jedis.del(key);
        } catch (JedisException e) {
            throw new KeyValueStoreException("Error during KeyValue DELETE for key: " + key, e);
        } finally {
            closeJedis(jedis);
        }
    }

    @Override
    public boolean supportsBatchOperations() {
        return true;
    }

    /**
     * Reads all the given keys in one MGET round trip.
     */
    @Override
    public List<String> getMultiple(List<String> keys) {
        if (keys == null || keys.isEmpty()) {
            return Collections.emptyList();
        }
        Jedis jedis = null;
        try {
            jedis = getJedis();
            if (jedis == null) {
                throw new KeyValueStoreException("Failed to get connection from KeyValue pool for MGET operation.");
            }
            return jedis.mget(keys.toArray(new String[0]));
        } catch (JedisException e) {
            throw new KeyValueStoreException("Error during KeyValue MGET for " + keys.size() + " keys", e);
        } finally {
            closeJedis(jedis);
        }
    }

    /**
     * Sends all the given operations in one pipeline round trip. A command that Redis rejects
     * gets a {@link KeyValueStoreException} as its reply; the other replies are not affected.
     * Throws {@link KeyValueStoreUnavailableException} only when no connection was obtained, so nothing was sent.
     * Any other failure may come after Redis applied some or all of the commands: Jedis writes queued commands
     * to the socket whenever its 8 KB buffer fills, and a connection can drop while the replies are read.
     */
    @Override
    public List<Object> executeBatch(List<KeyValueStoreOperation> operations) {
        if (operations == null || operations.isEmpty()) {
            return Collections.emptyList();
        }
        Jedis jedis = null;
        try {
            jedis = getJedis();
            if (jedis == null) {
                throw new KeyValueStoreUnavailableException(
                        "Failed to get connection from KeyValue pool for pipeline operation.");
            }
            Pipeline pipeline = jedis.pipelined();
            List<Response<?>> responses = new ArrayList<>(operations.size());
            for (KeyValueStoreOperation operation : operations) {
                responses.add(queue(pipeline, operation));
            }
            pipeline.sync();

            List<Object> replies = new ArrayList<>(operations.size());
            for (int i = 0; i < responses.size(); i++) {
                try {
                    replies.add(responses.get(i).get());
                } catch (JedisDataException e) {
                    replies.add(new KeyValueStoreException("Error during KeyValue " + operations.get(i), e));
                }
            }
            return replies;
        } catch (JedisException e) {
            throw new KeyValueStoreException("Error during KeyValue pipeline of " + operations.size()
                    + " operations", e);
        } finally {
            closeJedis(jedis);
        }
    }

    private static Response<?> queue(Pipeline pipeline, KeyValueStoreOperation operation) {
        String key = operation.getKey();
        switch (operation.getType()) {
            case INCRBY:
                return pipeline.incrBy(key, operation.getAmount());
            case DECRBY:
                return pipeline.decrBy(key, operation.getAmount());
            case PEXPIRE:
                return pipeline.pexpire(key, operation.getTtlMillis());
            case PSETEX:
                return pipeline.psetex(key, operation.getTtlMillis(), operation.getValue());
            case SET_NX_PX:
                return pipeline.set(key, operation.getValue(), SetParams.setParams().nx().px(operation.getTtlMillis()));
            default:
                throw new KeyValueStoreException("Unsupported operation: " + operation);
        }
    }
}
