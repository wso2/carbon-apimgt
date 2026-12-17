/*
 * Copyright (c) 2026, WSO2 LLC. (http://www.wso2.com) All Rights Reserved.
 *
 * WSO2 LLC. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.wso2.carbon.apimgt.gateway.mediators;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PowerMockIgnore;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;
import org.wso2.carbon.apimgt.gateway.internal.ServiceReferenceHolder;
import org.wso2.carbon.apimgt.impl.APIManagerConfiguration;
import org.wso2.carbon.apimgt.impl.APIManagerConfigurationService;
import software.amazon.awssdk.services.lambda.LambdaClient;

/**
 * Unit tests for how {@link AWSLambdaMediator} creates its Lambda client.
 */
@RunWith(PowerMockRunner.class)
@PrepareForTest({ServiceReferenceHolder.class})
@PowerMockIgnore({"javax.net.ssl.*", "javax.management.*", "javax.crypto.*", "software.amazon.awssdk.*",
        "org.apache.http.*"})
public class AWSLambdaMediatorTest {

    private AWSLambdaMediator mediator;

    @Before
    public void setUp() {

        ServiceReferenceHolder holder = Mockito.mock(ServiceReferenceHolder.class);
        APIManagerConfigurationService configService = Mockito.mock(APIManagerConfigurationService.class);
        APIManagerConfiguration config = Mockito.mock(APIManagerConfiguration.class);
        PowerMockito.mockStatic(ServiceReferenceHolder.class);
        PowerMockito.when(ServiceReferenceHolder.getInstance()).thenReturn(holder);
        Mockito.when(holder.getApiManagerConfigurationService()).thenReturn(configService);
        Mockito.when(configService.getAPIManagerConfiguration()).thenReturn(config);

        mediator = new AWSLambdaMediator();
        mediator.setAccessKey("AKIAIOSFODNN7EXAMPLE");
        mediator.setRegion("us-east-1");
        mediator.setResourceName("arn:aws:lambda:us-east-1:123456789012:function:test");
    }

    @After
    public void tearDown() {

        mediator.destroy();
    }

    @Test
    public void testClientCreatedAtInitWithPlainSecretKey() {

        mediator.setSecretKey("wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY");
        mediator.init(null);
        LambdaClient client = mediator.getLambdaClient();
        Assert.assertNotNull(client);
        Assert.assertSame("The client created at init should be reused", client, mediator.getLambdaClient());
    }

    /**
     * With secure vault enabled the secret key is a wso2:vault-lookup expression. Synapse sets it on the class
     * mediator only when a message is mediated, so it is still empty when init() runs.
     */
    @Test
    public void testClientCreatedOnFirstRequestWhenSecretKeyIsResolvedLater() {

        mediator.init(null);
        // Synapse's ClassMediator sets the evaluated vault-lookup expression before calling mediate().
        mediator.setSecretKey("wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY");
        LambdaClient client = mediator.getLambdaClient();
        Assert.assertNotNull("The client should be created once the secret key is available", client);
        Assert.assertSame("The client should be created only once", client, mediator.getLambdaClient());
    }

    @Test
    public void testNoClientWhenSecretKeyIsNeverAvailable() {

        mediator.init(null);
        Assert.assertNull(mediator.getLambdaClient());
    }
}
