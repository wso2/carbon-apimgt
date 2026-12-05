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
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.wso2.carbon.apimgt.rest.api.publisher.v1.common.mappings;

import org.junit.Assert;
import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * Guards the wiring of the {@code platformGatewayImport} flag (issue 21228): only the API import passes it; the
 * normal REST update and create paths keep calling the flag-less signatures. The import flow itself needs a full
 * APIM runtime, so the call sites are asserted on the source.
 */
public class PlatformGatewayCallerWiringTest {

    private static final String BASE =
            "src/main/java/org/wso2/carbon/apimgt/rest/api/publisher/v1/common/mappings/";

    @Test
    public void onlyTheGatewayImportCallersPassTheFlag() throws Exception {

        String importUtils = new String(Files.readAllBytes(Paths.get(BASE + "ImportUtils.java")));
        // API import, overwrite path and create path
        Assert.assertEquals(1, importUtils.split("validationResponse, false, true\\);", -1).length - 1);
        Assert.assertEquals(1, importUtils.split("organization,\n                                    null, true\\);",
                -1).length - 1);
        // the MCP import has no gateway-ownership fields and keeps its own overload untouched
        Assert.assertTrue(importUtils.contains(".prepareForUpdateApi(targetApi, importedApiDTO, apiProvider, "
                + "tokenScopes);"));

        String common = new String(Files.readAllBytes(Paths.get(BASE + "PublisherCommonUtils.java")));
        Assert.assertTrue(common.contains("prepareForUpdateApi(originalAPI, apiDtoToUpdate, apiProvider, tokenScopes, "
                + "false);"));
        Assert.assertTrue(common.contains("return prepareToCreateAPIByDTO(apiDtoTypeWrapper, apiProvider, username, "
                + "organization, false);"));
        Assert.assertTrue(common.contains("return addAPIWithGeneratedSwaggerDefinition(dtoWrapper, oasVersion, "
                + "username, organization, orgInfo, false);"));
        Assert.assertTrue(common.contains("generateSoapToRestSequences, false);"));
        // an update keeps the stored gateway ownership, so an ordinary update maps the context like the import did
        Assert.assertTrue(common.contains("apiDtoToUpdate.setGatewayType(originalAPI.getGatewayType());"));
        Assert.assertTrue(common.contains("apiDtoToUpdate.setInitiatedFromGateway(true);"));
        // a rejected context must be detected before the existing endpoints are dropped
        Assert.assertTrue(importUtils.indexOf("PublisherCommonUtils.resolveContextForUpdate(targetApi, "
                + "importedApiDTO, apiProvider, true,") > 0);
        Assert.assertTrue(importUtils.indexOf("PublisherCommonUtils.resolveContextForUpdate(targetApi, "
                + "importedApiDTO, apiProvider, true,") < importUtils.indexOf("dropAPIEndpoints(targetApi, "
                + "apiProvider);"));
        // the REST create/update endpoints call the public flag-less methods
        Assert.assertTrue(common.contains("prepareForUpdateApi(\n                    originalAPI, "
                + "(APIDTO) apiDtoToUpdate.getWrappedDTO(), apiProvider, tokenScopes\n            );"));
    }
}
