/*
 *  Copyright (c) 2026, WSO2 LLC (http://www.wso2.com)
 *
 *  WSO2 LLC licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except
 *  in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing,
 *  software distributed under the License is distributed on an
 *  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 *  KIND, either express or implied.  See the License for the
 *  specific language governing permissions and limitations
 *  under the License.
 */

package org.wso2.carbon.apimgt.impl.dao.test;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.xml.namespace.QName;
import javax.xml.stream.XMLStreamException;
import org.apache.axiom.om.OMElement;
import org.apache.axiom.om.impl.builder.StAXOMBuilder;
import org.apache.commons.dbcp.BasicDataSource;
import org.apache.commons.io.FileUtils;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.powermock.modules.junit4.PowerMockRunner;
import org.wso2.carbon.apimgt.api.model.APIKeyInfo;
import org.wso2.carbon.apimgt.impl.APIManagerConfiguration;
import org.wso2.carbon.apimgt.impl.APIManagerConfigurationServiceImpl;
import org.wso2.carbon.apimgt.impl.dao.ApiKeyMgtDAO;
import org.wso2.carbon.apimgt.impl.dto.APIKeyDTO;
import org.wso2.carbon.apimgt.impl.internal.ServiceReferenceHolder;
import org.wso2.carbon.apimgt.impl.utils.APIMgtDBUtil;

/**
 * Tests that a regenerated API key keeps its place in the API key lists. Regenerating a key revokes the old row and
 * adds a new one with the same name. Keys with the same name are sorted by created time.
 */
@RunWith(PowerMockRunner.class)
public class ApiKeyMgtDAOTest {

    private static final String ORGANIZATION = "carbon.super";
    private static final String KEY_TYPE = "PRODUCTION";
    private static final String USER = "apiKeyUser";
    private static final List<String> EXPECTED_ORDER = Arrays.asList("key-a", "key-b", "key-c");

    private ApiKeyMgtDAO apiKeyMgtDAO;
    private String apiUuid;
    private String applicationUuid;
    private int keyCount;

    @Before
    public void setUp() throws Exception {
        String dbConfigPath = System.getProperty("APIManagerDBConfigurationPath");
        APIManagerConfiguration config = new APIManagerConfiguration();
        initializeDatabase(dbConfigPath);
        config.load(dbConfigPath);
        ServiceReferenceHolder.getInstance().setAPIManagerConfigurationService(new APIManagerConfigurationServiceImpl
                (config));
        APIMgtDBUtil.initialize();
        apiKeyMgtDAO = ApiKeyMgtDAO.getInstance();
        apiUuid = addApi();
        applicationUuid = addApplication();
    }

    // The other DAO tests share this database, so do not leave rows behind
    @After
    public void tearDown() throws Exception {
        delete("DELETE FROM AM_API_KEY_API_MAPPING WHERE API_UUID = ?", apiUuid);
        delete("DELETE FROM AM_API_KEY_APPLICATION_MAPPING WHERE APPLICATION_UUID = ?", applicationUuid);
        delete("DELETE FROM AM_API_KEY WHERE AUTHZ_USER = ?", USER);
        delete("DELETE FROM AM_API WHERE API_UUID = ?", apiUuid);
        delete("DELETE FROM AM_APPLICATION WHERE UUID = ?", applicationUuid);
    }

    @Test
    public void testRegeneratedKeyKeepsItsPlaceInApiKeyList() throws Exception {
        addKeysAndRegenerateFirst(apiUuid, null);

        Assert.assertEquals(EXPECTED_ORDER, getNames(apiKeyMgtDAO.getAPIKeys(apiUuid, USER)));
    }

    @Test
    public void testRegeneratedKeyKeepsItsPlaceInApplicationKeyList() throws Exception {
        addKeysAndRegenerateFirst(null, applicationUuid);

        Assert.assertEquals(EXPECTED_ORDER,
                getNames(apiKeyMgtDAO.getAPIKeys(applicationUuid, KEY_TYPE, ORGANIZATION, USER)));
    }

    @Test
    public void testRegeneratedKeyKeepsItsPlaceInAssociatedKeyList() throws Exception {
        addKeysAndRegenerateFirst(apiUuid, applicationUuid);

        Assert.assertEquals(EXPECTED_ORDER,
                getNames(apiKeyMgtDAO.getAPIKeyAssociations(applicationUuid, KEY_TYPE, ORGANIZATION, USER)));
    }

    @Test
    public void testKeysWithSameNameAreSortedByCreatedTimeInApiKeyList() throws Exception {
        List<String> expectedOrder = addKeysWithSameName(apiUuid, null);

        Assert.assertEquals(expectedOrder, getIds(apiKeyMgtDAO.getAPIKeys(apiUuid, USER)));
    }

    @Test
    public void testKeysWithSameNameAreSortedByCreatedTimeInApplicationKeyList() throws Exception {
        List<String> expectedOrder = addKeysWithSameName(null, applicationUuid);

        Assert.assertEquals(expectedOrder,
                getIds(apiKeyMgtDAO.getAPIKeys(applicationUuid, KEY_TYPE, ORGANIZATION, USER)));
    }

    @Test
    public void testKeysWithSameNameAreSortedByCreatedTimeInAssociatedKeyList() throws Exception {
        List<String> expectedOrder = addKeysWithSameName(apiUuid, applicationUuid);

        Assert.assertEquals(expectedOrder,
                getIds(apiKeyMgtDAO.getAPIKeyAssociations(applicationUuid, KEY_TYPE, ORGANIZATION, USER)));
    }

    private void addKeysAndRegenerateFirst(String apiId, String applicationId) throws Exception {
        String firstKeyId = addKey("key-a", apiId, applicationId);
        addKey("key-b", apiId, applicationId);
        addKey("key-c", apiId, applicationId);

        apiKeyMgtDAO.revokeAPIKeyViaUser(firstKeyId, USER);
        addKey("key-a", apiId, applicationId);
    }

    // Adds the newer key first, so sorting only by name does not give the expected order
    private List<String> addKeysWithSameName(String apiId, String applicationId) throws Exception {
        long createdTime = System.currentTimeMillis();
        String newerKeyId = addKey("key-a", apiId, applicationId, createdTime + 1000L);
        String olderKeyId = addKey("key-a", apiId, applicationId, createdTime);
        return Arrays.asList(olderKeyId, newerKeyId);
    }

    private String addKey(String name, String apiId, String applicationId) throws Exception {
        return addKey(name, apiId, applicationId, System.currentTimeMillis() + keyCount * 1000L);
    }

    private String addKey(String name, String apiId, String applicationId, long createdTime) throws Exception {
        keyCount++;
        // Ids grow with each key, so the regenerated key is last both by insertion and by primary key
        String keyId = keyCount + "-" + UUID.randomUUID();
        APIKeyDTO key = new APIKeyDTO();
        key.setKeyId(keyId);
        key.setKeyName(name);
        key.setKeyType(KEY_TYPE);
        key.setApiKeyProperties(Collections.emptyMap());
        key.setAuthUser(USER);
        key.setCreatedTime(createdTime);
        key.setValidityPeriod(-1);
        key.setApiId(apiId);
        key.setApplicationId(applicationId);
        apiKeyMgtDAO.addAPIKey("hash-" + keyId, key);
        return keyId;
    }

    private List<String> getNames(List<APIKeyInfo> keys) {
        return keys.stream().map(APIKeyInfo::getKeyName).collect(Collectors.toList());
    }

    private List<String> getIds(List<APIKeyInfo> keys) {
        return keys.stream().map(APIKeyInfo::getKeyUUID).collect(Collectors.toList());
    }

    private String addApi() throws SQLException {
        String uuid = UUID.randomUUID().toString();
        try (Connection connection = APIMgtDBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO AM_API (API_PROVIDER, API_NAME, API_VERSION, CONTEXT, API_UUID, ORGANIZATION) "
                             + "VALUES (?, ?, '1.0.0', ?, ?, ?)")) {
            statement.setString(1, USER);
            statement.setString(2, "api-" + uuid);
            statement.setString(3, "/" + uuid);
            statement.setString(4, uuid);
            statement.setString(5, ORGANIZATION);
            statement.executeUpdate();
        }
        return uuid;
    }

    private String addApplication() throws SQLException {
        String uuid = UUID.randomUUID().toString();
        try (Connection connection = APIMgtDBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO AM_APPLICATION (NAME, SUBSCRIBER_ID, UUID, ORGANIZATION) VALUES (?, 1, ?, ?)")) {
            statement.setString(1, "app-" + uuid);
            statement.setString(2, uuid);
            statement.setString(3, ORGANIZATION);
            statement.executeUpdate();
        }
        return uuid;
    }

    private void delete(String sql, String value) throws SQLException {
        try (Connection connection = APIMgtDBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, value);
            statement.executeUpdate();
        }
    }

    private static void initializeDatabase(String configFilePath) {

        try (InputStream in = FileUtils.openInputStream(new File(configFilePath))) {
            StAXOMBuilder builder = new StAXOMBuilder(in);
            String dataSource = builder.getDocumentElement().getFirstChildWithName(new QName("DataSourceName")).
                    getText();
            OMElement databaseElement = builder.getDocumentElement().getFirstChildWithName(new QName("Database"));
            String databaseURL = databaseElement.getFirstChildWithName(new QName("URL")).getText();
            String databaseUser = databaseElement.getFirstChildWithName(new QName("Username")).getText();
            String databasePass = databaseElement.getFirstChildWithName(new QName("Password")).getText();
            String databaseDriver = databaseElement.getFirstChildWithName(new QName("Driver")).getText();

            BasicDataSource basicDataSource = new BasicDataSource();
            basicDataSource.setDriverClassName(databaseDriver);
            basicDataSource.setUrl(databaseURL);
            basicDataSource.setUsername(databaseUser);
            basicDataSource.setPassword(databasePass);

            // Create initial context
            System.setProperty(Context.INITIAL_CONTEXT_FACTORY,
                    "org.apache.naming.java.javaURLContextFactory");
            System.setProperty(Context.URL_PKG_PREFIXES,
                    "org.apache.naming");
            try {
                InitialContext.doLookup("java:/comp/env/jdbc/WSO2AM_DB");
            } catch (NamingException e) {
                InitialContext ic = new InitialContext();
                ic.createSubcontext("java:");
                ic.createSubcontext("java:/comp");
                ic.createSubcontext("java:/comp/env");
                ic.createSubcontext("java:/comp/env/jdbc");

                ic.bind("java:/comp/env/jdbc/WSO2AM_DB", basicDataSource);
            }
        } catch (XMLStreamException e) {
            e.printStackTrace();
        } catch (IOException e) {
            e.printStackTrace();
        } catch (NamingException e) {
            e.printStackTrace();
        }
    }
}
