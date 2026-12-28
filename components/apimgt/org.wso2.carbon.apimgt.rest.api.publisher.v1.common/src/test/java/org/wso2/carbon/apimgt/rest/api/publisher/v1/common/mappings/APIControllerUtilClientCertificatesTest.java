/*
 * Copyright (c) 2026, WSO2 LLC. (http://www.wso2.org) All Rights Reserved.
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

package org.wso2.carbon.apimgt.rest.api.publisher.v1.common.mappings;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.powermock.reflect.Whitebox;
import org.wso2.carbon.apimgt.api.APIManagementException;
import org.wso2.carbon.apimgt.api.model.APIIdentifier;
import org.wso2.carbon.apimgt.impl.APIConstants;
import org.wso2.carbon.apimgt.impl.importexport.ImportExportConstants;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Tests for the validation of client certificate paths given in the params file of an imported API.
 */
public class APIControllerUtilClientCertificatesTest {

    private static final String HANDLE_CLIENT_CERTIFICATES = "handleClientCertificates";

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    private static JsonArray certificate(String path, String keyType) {

        JsonObject certificate = new JsonObject();
        certificate.addProperty(ImportExportConstants.ALIAS_JSON_KEY, "client_alias");
        certificate.addProperty(ImportExportConstants.CERTIFICATE_TIER_NAME_PROPERTY, "Unlimited");
        certificate.addProperty(ImportExportConstants.CERTIFICATE_PATH_PROPERTY, path);
        certificate.addProperty(ImportExportConstants.KEY_TYPE_JSON_KEY, keyType);
        JsonArray certificates = new JsonArray();
        certificates.add(certificate);
        return certificates;
    }

    private static void writeFile(File file, String content) throws IOException {

        file.getParentFile().mkdirs();
        try (OutputStream out = new FileOutputStream(file)) {
            out.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }

    private void assertPathIsRejected(String path) throws Exception {

        String archive = temporaryFolder.newFolder().getAbsolutePath();
        try {
            Whitebox.invokeMethod(APIControllerUtil.class, HANDLE_CLIENT_CERTIFICATES,
                    certificate(path, APIConstants.API_KEY_TYPE_PRODUCTION),
                    new APIIdentifier("admin", "TestAPI", "1.0.0"), archive);
            Assert.fail("Certificate path " + path + " should have been rejected");
        } catch (APIManagementException e) {
            Assert.assertTrue(e.getMessage().contains("Invalid certificate path"));
        }
        // nothing is created in the archive for a rejected path
        Assert.assertFalse(new File(archive + ImportExportConstants.CLIENT_CERTIFICATES_DIRECTORY_PATH).exists());
    }

    @Test
    public void testPathWithForwardSlashIsRejected() throws Exception {

        assertPathIsRejected("../../outside.crt");
    }

    @Test
    public void testPathWithBackslashIsRejected() throws Exception {

        assertPathIsRejected("..\\outside.crt");
    }

    @Test
    public void testCurrentDirectoryPathIsRejected() throws Exception {

        assertPathIsRejected(".");
    }

    @Test
    public void testParentDirectoryPathIsRejected() throws Exception {

        assertPathIsRejected("..");
    }

    @Test
    public void testBareFileNameIsMovedToClientCertificatesDirectory() throws Exception {

        String archive = temporaryFolder.newFolder().getAbsolutePath();
        String sourceDirectory = archive + ImportExportConstants.DEPLOYMENT_DIRECTORY
                + ImportExportConstants.CERTIFICATE_DIRECTORY + File.separator;
        writeFile(new File(sourceDirectory + APIConstants.API_KEY_TYPE_PRODUCTION, "prod.crt"), "production");
        writeFile(new File(sourceDirectory + APIConstants.API_KEY_TYPE_SANDBOX, "sandbox.crt"), "sandbox");
        JsonArray certificates = certificate("prod.crt", APIConstants.API_KEY_TYPE_PRODUCTION);
        certificates.addAll(certificate("sandbox.crt", APIConstants.API_KEY_TYPE_SANDBOX));

        Whitebox.invokeMethod(APIControllerUtil.class, HANDLE_CLIENT_CERTIFICATES, certificates,
                new APIIdentifier("admin", "TestAPI", "1.0.0"), archive);

        String clientCertificates = archive + ImportExportConstants.CLIENT_CERTIFICATES_DIRECTORY_PATH
                + File.separator;
        Assert.assertTrue(new File(clientCertificates + APIConstants.API_KEY_TYPE_PRODUCTION, "prod.crt").isFile());
        Assert.assertTrue(new File(clientCertificates + APIConstants.API_KEY_TYPE_SANDBOX, "sandbox.crt").isFile());
    }

    @Test
    public void testMissingCertificateFileFailsTheImport() throws Exception {

        String archive = temporaryFolder.newFolder().getAbsolutePath();
        try {
            Whitebox.invokeMethod(APIControllerUtil.class, HANDLE_CLIENT_CERTIFICATES,
                    certificate("missing.crt", APIConstants.API_KEY_TYPE_PRODUCTION),
                    new APIIdentifier("admin", "TestAPI", "1.0.0"), archive);
            Assert.fail("A certificate file that is not in the archive should fail the import");
        } catch (APIManagementException e) {
            Assert.assertTrue(e.getMessage().contains("missing.crt"));
        }
    }
}
