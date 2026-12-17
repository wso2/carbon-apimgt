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

package org.wso2.carbon.apimgt.impl.utils;

import org.junit.Assert;
import org.junit.Test;
import org.mockito.Mockito;
import org.wso2.carbon.registry.core.Registry;
import org.wso2.carbon.registry.core.Resource;

import java.util.HashMap;

/**
 * Tests for {@link IndexerUtil}.
 */
public class IndexerUtilTest {

    private static final String PROVIDER_ROOT = "/_system/governance/apimgt/applicationdata/provider/";

    @Test
    public void testAPIPathForOpenAPIDefinition() {
        Assert.assertEquals(PROVIDER_ROOT + "admin/PizzaShack/1.0.0/api",
                IndexerUtil.getAssociatedAPIPath(PROVIDER_ROOT + "admin/PizzaShack/1.0.0/swagger.json"));
    }

    @Test
    public void testAPIPathForGraphQLSchemaOfPrimaryUserStoreUser() {
        Assert.assertEquals(PROVIDER_ROOT + "admin/TempGraph/1.0.0/api", IndexerUtil.getAssociatedAPIPath(
                PROVIDER_ROOT + "admin/TempGraph/1.0.0/admin--TempGraph1.0.0.graphql"));
        Assert.assertEquals(PROVIDER_ROOT + "publisher-AT-gmail.com/TempGraph/1.0.0/api",
                IndexerUtil.getAssociatedAPIPath(PROVIDER_ROOT
                        + "publisher-AT-gmail.com/TempGraph/1.0.0/publisher-AT-gmail.com--TempGraph1.0.0.graphql"));
    }

    @Test
    public void testAPIPathForGraphQLSchemaOfSecondaryUserStoreUser() {
        String provider = "WSO2.COM/publisher-AT-gmail.com-AT-test.org";
        Assert.assertEquals(PROVIDER_ROOT + provider + "/TempGraph/1.0.0/api", IndexerUtil.getAssociatedAPIPath(
                PROVIDER_ROOT + provider + "/TempGraph/1.0.0/" + provider + "--TempGraph1.0.0.graphql"));
    }

    @Test
    public void testAPIPathForWSDLOfSecondaryUserStoreUser() {
        String provider = "WSO2.COM/admin";
        Assert.assertEquals(PROVIDER_ROOT + provider + "/PhoneVerify/1.0.0/api", IndexerUtil.getAssociatedAPIPath(
                PROVIDER_ROOT + provider + "/PhoneVerify/1.0.0/" + provider + "--PhoneVerify1.0.0.wsdl"));
    }

    @Test
    public void testAPIPathWhenNameContainsProviderSeparator() {
        Assert.assertEquals(PROVIDER_ROOT + "admin/my--api/1.0.0/api", IndexerUtil.getAssociatedAPIPath(
                PROVIDER_ROOT + "admin/my--api/1.0.0/admin--my--api1.0.0.graphql"));
    }

    @Test
    public void testFetchDetailsLooksUpAPIInSchemaDirectoryForSecondaryUserStoreUser() throws Exception {
        String provider = "WSO2.COM/publisher-AT-gmail.com-AT-test.org";
        String apiDirectory = PROVIDER_ROOT + provider + "/TempGraph/1.0.0/";
        Registry registry = Mockito.mock(Registry.class);
        Resource schema = Mockito.mock(Resource.class);
        Mockito.when(schema.getPath()).thenReturn(apiDirectory + provider + "--TempGraph1.0.0.graphql");

        IndexerUtil.fetchRequiredDetailsFromAssociatedAPI(registry, schema, new HashMap<>());

        Mockito.verify(registry).resourceExists(apiDirectory + "api");
        Mockito.verify(registry, Mockito.never()).resourceExists(apiDirectory + "WSO2.COM/api");
    }
}
