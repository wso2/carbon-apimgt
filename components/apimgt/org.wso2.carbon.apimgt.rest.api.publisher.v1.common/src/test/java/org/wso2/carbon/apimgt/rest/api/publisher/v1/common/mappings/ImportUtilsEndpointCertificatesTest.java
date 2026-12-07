/*
 * Copyright (c) 2026, WSO2 LLC. (http://www.wso2.com).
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

import org.apache.commons.codec.binary.Base64;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;
import org.powermock.reflect.Whitebox;
import org.wso2.carbon.apimgt.api.APIManagementException;
import org.wso2.carbon.apimgt.api.APIProvider;
import org.wso2.carbon.apimgt.api.dto.CertificateMetadataDTO;
import org.wso2.carbon.apimgt.api.model.API;
import org.wso2.carbon.apimgt.api.model.APIEndpointInfo;
import org.wso2.carbon.apimgt.api.model.APIIdentifier;
import org.wso2.carbon.apimgt.api.model.Backend;
import org.wso2.carbon.apimgt.impl.certificatemgt.CertificateManagerImpl;
import org.wso2.carbon.apimgt.impl.certificatemgt.ResponseCode;
import org.wso2.carbon.apimgt.impl.importexport.ExportFormat;
import org.wso2.carbon.apimgt.impl.importexport.ImportExportConstants;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.APIDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.MCPServerDTO;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Unit tests for adding the endpoint certificates of an imported API archive
 * ({@code ImportUtils.addEndpointCertificates}).
 */
@RunWith(PowerMockRunner.class)
@PrepareForTest({CertificateManagerImpl.class})
public class ImportUtilsEndpointCertificatesTest {

    private static final int TENANT_ID = -1234;
    private static final String PROVIDER = "admin";
    private static final String DEFAULT_URL = "https://default.example.com/v1";
    private static final String EXTRA1_URL = "https://extra1.example.com/v1";
    private static final String EXTRA2_URL = "https://extra2.example.com/v1";
    private static final String DEFAULT_ALIAS = "default_alias";
    private static final String EXTRA1_ALIAS = "extra1_alias";
    private static final String EXTRA2_ALIAS = "extra2_alias";

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    private APIProvider apiProvider;
    private API importedApi;
    /** Aliases in the mocked trust store; addCertificate adds to it. */
    private final Set<String> presentAliases = new HashSet<>();

    @Before
    public void init() throws Exception {

        importedApi = new API(new APIIdentifier(PROVIDER, "TestAPI", "1.0.0"));
        apiProvider = Mockito.mock(APIProvider.class);
        Mockito.when(apiProvider.isCertificatePresent(ArgumentMatchers.eq(TENANT_ID), ArgumentMatchers.anyString()))
                .thenAnswer(invocation -> presentAliases.contains(invocation.<String>getArgument(1)));
        Mockito.when(apiProvider.addCertificate(ArgumentMatchers.anyString(), ArgumentMatchers.anyString(),
                ArgumentMatchers.anyString(), ArgumentMatchers.anyString())).thenAnswer(invocation -> {
            presentAliases.add(invocation.getArgument(2));
            return ResponseCode.SUCCESS.getResponseCode();
        });
        Mockito.when(apiProvider.updateCertificate(ArgumentMatchers.anyString(), ArgumentMatchers.anyString()))
                .thenReturn(ResponseCode.SUCCESS.getResponseCode());
    }

    private static String body(String alias) {

        return "Q0VSVElGSUNBVEUt" + alias;
    }

    private static String crt(String body) {

        return "-----BEGIN CERTIFICATE-----\n" + body + "\n-----END CERTIFICATE-----";
    }

    private static void write(File file, String content) throws IOException {

        try (OutputStream out = new FileOutputStream(file)) {
            out.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }

    /** Writes Endpoint-certificates/ with one .crt file per alias and a certificates file listing the entries. */
    private String archive(boolean json, String[]... entries) throws IOException {

        File archive = temporaryFolder.newFolder();
        File directory = new File(archive, ImportExportConstants.ENDPOINT_CERTIFICATES_DIRECTORY);
        Assert.assertTrue(directory.mkdirs());
        StringBuilder yaml = new StringBuilder("type: endpoint_certificates\nversion: v4.7.0\ndata:\n");
        StringBuilder jsonData = new StringBuilder();
        for (String[] entry : entries) {
            String alias = entry[0];
            write(new File(directory, alias + ".crt"), crt(body(alias)));
            yaml.append("  - alias: ").append(alias).append('\n')
                    .append("    endpoint: ").append(entry[1]).append('\n')
                    .append("    certificate: ").append(alias).append(".crt\n");
            jsonData.append(jsonData.length() == 0 ? "" : ",").append("{\"alias\":\"").append(alias)
                    .append("\",\"endpoint\":\"").append(entry[1]).append("\",\"certificate\":\"").append(alias)
                    .append(".crt\"}");
        }
        String fileName = ImportExportConstants.ENDPOINTS_CERTIFICATE_FILE.substring(1);
        if (json) {
            write(new File(directory, fileName + ImportExportConstants.JSON_EXTENSION),
                    "{\"type\":\"endpoint_certificates\",\"version\":\"v4.7.0\",\"data\":[" + jsonData + "]}");
        } else {
            write(new File(directory, fileName + ImportExportConstants.YAML_EXTENSION), yaml.toString());
        }
        return archive.getAbsolutePath();
    }

    private void importCertificates(String archivePath) throws Exception {

        Whitebox.invokeMethod(ImportUtils.class, "addEndpointCertificates", archivePath, importedApi, apiProvider,
                TENANT_ID);
    }

    // Certificates are matched by scheme://host, as in CertificateMgtDAO.
    private static String hostOf(String url) {

        return url.replaceFirst("^([^:/]+://[^:/]+).*$", "$1");
    }

    @Test
    public void testEveryCertificateEntryIsImported() throws Exception {

        String archivePath = archive(false, new String[]{DEFAULT_ALIAS, DEFAULT_URL},
                new String[]{EXTRA1_ALIAS, EXTRA1_URL}, new String[]{EXTRA2_ALIAS, EXTRA2_URL});

        importCertificates(archivePath);

        Mockito.verify(apiProvider).addCertificate(PROVIDER, body(DEFAULT_ALIAS), DEFAULT_ALIAS, DEFAULT_URL);
        Mockito.verify(apiProvider).addCertificate(PROVIDER, body(EXTRA1_ALIAS), EXTRA1_ALIAS, EXTRA1_URL);
        Mockito.verify(apiProvider).addCertificate(PROVIDER, body(EXTRA2_ALIAS), EXTRA2_ALIAS, EXTRA2_URL);
        Mockito.verify(apiProvider, Mockito.never()).updateCertificate(ArgumentMatchers.anyString(),
                ArgumentMatchers.anyString());
    }

    @Test
    public void testAliasListedTwiceIsAddedOnceAndThenUpdated() throws Exception {

        String archivePath = archive(false, new String[]{DEFAULT_ALIAS, DEFAULT_URL},
                new String[]{DEFAULT_ALIAS, DEFAULT_URL}, new String[]{EXTRA1_ALIAS, EXTRA1_URL});

        importCertificates(archivePath);

        Mockito.verify(apiProvider, Mockito.times(1)).addCertificate(PROVIDER, body(DEFAULT_ALIAS), DEFAULT_ALIAS,
                DEFAULT_URL);
        Mockito.verify(apiProvider, Mockito.times(1)).updateCertificate(body(DEFAULT_ALIAS), DEFAULT_ALIAS);
        Mockito.verify(apiProvider).addCertificate(PROVIDER, body(EXTRA1_ALIAS), EXTRA1_ALIAS, EXTRA1_URL);
    }

    @Test
    public void testAliasAlreadyInTargetIsUpdatedNotAdded() throws Exception {

        presentAliases.add(EXTRA1_ALIAS);
        String archivePath = archive(false, new String[]{DEFAULT_ALIAS, DEFAULT_URL},
                new String[]{EXTRA1_ALIAS, EXTRA1_URL});

        importCertificates(archivePath);

        Mockito.verify(apiProvider).updateCertificate(body(EXTRA1_ALIAS), EXTRA1_ALIAS);
        Mockito.verify(apiProvider, Mockito.never()).addCertificate(ArgumentMatchers.anyString(),
                ArgumentMatchers.anyString(), ArgumentMatchers.eq(EXTRA1_ALIAS), ArgumentMatchers.anyString());
        Mockito.verify(apiProvider).addCertificate(PROVIDER, body(DEFAULT_ALIAS), DEFAULT_ALIAS, DEFAULT_URL);
    }

    @Test
    public void testAliasExistingInTrustStoreFallsBackToUpdate() throws Exception {

        Mockito.when(apiProvider.addCertificate(PROVIDER, body(EXTRA1_ALIAS), EXTRA1_ALIAS, EXTRA1_URL))
                .thenReturn(ResponseCode.ALIAS_EXISTS_IN_TRUST_STORE.getResponseCode());
        String archivePath = archive(false, new String[]{EXTRA1_ALIAS, EXTRA1_URL});

        importCertificates(archivePath);

        Mockito.verify(apiProvider).updateCertificate(body(EXTRA1_ALIAS), EXTRA1_ALIAS);
    }

    @Test
    public void testFailureOfOneCertificateDoesNotStopTheOthers() throws Exception {

        Mockito.when(apiProvider.addCertificate(PROVIDER, body(EXTRA1_ALIAS), EXTRA1_ALIAS, EXTRA1_URL))
                .thenThrow(new APIManagementException("Simulated failure"));
        String archivePath = archive(false, new String[]{DEFAULT_ALIAS, DEFAULT_URL},
                new String[]{EXTRA1_ALIAS, EXTRA1_URL}, new String[]{EXTRA2_ALIAS, EXTRA2_URL});

        importCertificates(archivePath);

        Mockito.verify(apiProvider).addCertificate(PROVIDER, body(DEFAULT_ALIAS), DEFAULT_ALIAS, DEFAULT_URL);
        Mockito.verify(apiProvider).addCertificate(PROVIDER, body(EXTRA2_ALIAS), EXTRA2_ALIAS, EXTRA2_URL);
    }

    @Test
    public void testArchiveWithoutCertificatesFileImportsNothing() throws Exception {

        String archivePath = temporaryFolder.newFolder().getAbsolutePath();

        importCertificates(archivePath);

        Mockito.verify(apiProvider, Mockito.never()).addCertificate(ArgumentMatchers.anyString(),
                ArgumentMatchers.anyString(), ArgumentMatchers.anyString(), ArgumentMatchers.anyString());
        Mockito.verify(apiProvider, Mockito.never()).updateCertificate(ArgumentMatchers.anyString(),
                ArgumentMatchers.anyString());
    }

    @Test
    public void testJsonCertificatesFileIsImported() throws Exception {

        String archivePath = archive(true, new String[]{DEFAULT_ALIAS, DEFAULT_URL},
                new String[]{EXTRA1_ALIAS, EXTRA1_URL});

        importCertificates(archivePath);

        Mockito.verify(apiProvider).addCertificate(PROVIDER, body(DEFAULT_ALIAS), DEFAULT_ALIAS, DEFAULT_URL);
        Mockito.verify(apiProvider).addCertificate(PROVIDER, body(EXTRA1_ALIAS), EXTRA1_ALIAS, EXTRA1_URL);
    }

    @Test
    public void testExportThenImportRestoresTheCertificatesOfAdditionalEndpoints() throws Exception {

        Map<String, String> certificates = new LinkedHashMap<>();
        certificates.put(DEFAULT_ALIAS, DEFAULT_URL);
        certificates.put(EXTRA1_ALIAS, EXTRA1_URL);
        certificates.put(EXTRA2_ALIAS, EXTRA2_URL);
        mockCertificateStore(certificates);

        Map<String, Object> defaultConfig = new LinkedHashMap<>();
        Map<String, Object> defaultUrl = new LinkedHashMap<>();
        defaultUrl.put("url", DEFAULT_URL);
        defaultConfig.put("endpoint_type", "http");
        defaultConfig.put("production_endpoints", defaultUrl);
        APIDTO apiDto = new APIDTO();
        apiDto.setName("TestAPI");
        apiDto.setVersion("1.0.0");
        apiDto.setEndpointConfig(defaultConfig);
        String archivePath = temporaryFolder.newFolder().getAbsolutePath();

        ExportUtils.addEndpointCertificatesToArchive(archivePath, new APIDTOTypeWrapper(apiDto),
                Arrays.asList(additionalEndpoint("extra1", EXTRA1_URL), additionalEndpoint("extra2", EXTRA2_URL),
                        additionalEndpoint("extra3", "https://default.example.com/v2")), null,
                TENANT_ID, ExportFormat.YAML);
        importCertificates(archivePath);

        verifyImported(certificates);
    }

    @Test
    public void testExportThenImportRestoresTheCertificatesOfMcpServerBackends() throws Exception {

        Map<String, String> certificates = new LinkedHashMap<>();
        certificates.put(EXTRA1_ALIAS, EXTRA1_URL);
        certificates.put(EXTRA2_ALIAS, EXTRA2_URL);
        mockCertificateStore(certificates);
        Map<String, Object> config = new LinkedHashMap<>();
        Map<String, Object> production = new LinkedHashMap<>();
        Map<String, Object> sandbox = new LinkedHashMap<>();
        production.put("url", EXTRA1_URL);
        sandbox.put("url", EXTRA2_URL);
        config.put("endpoint_type", "http");
        config.put("production_endpoints", production);
        config.put("sandbox_endpoints", sandbox);
        Backend backend = new Backend();
        backend.setEndpointConfigFromMap(config);
        MCPServerDTO mcpServerDto = new MCPServerDTO();
        mcpServerDto.setName("TestMCPServer");
        mcpServerDto.setVersion("1.0.0");
        String archivePath = temporaryFolder.newFolder().getAbsolutePath();

        ExportUtils.addEndpointCertificatesToArchive(archivePath, new APIDTOTypeWrapper(mcpServerDto), null,
                Collections.singletonList(backend), TENANT_ID, ExportFormat.YAML);
        importCertificates(archivePath);

        verifyImported(certificates);
    }

    private static void mockCertificateStore(Map<String, String> certificates) throws Exception {

        CertificateManagerImpl certificateManager = Mockito.mock(CertificateManagerImpl.class);
        PowerMockito.mockStatic(CertificateManagerImpl.class);
        PowerMockito.when(CertificateManagerImpl.getInstance()).thenReturn(certificateManager);
        Mockito.when(certificateManager.getCertificates(ArgumentMatchers.eq(TENANT_ID), ArgumentMatchers.isNull(),
                ArgumentMatchers.anyString())).thenAnswer(invocation -> {
            String requestedHost = hostOf(invocation.<String>getArgument(2));
            List<CertificateMetadataDTO> matches = new ArrayList<>();
            for (Map.Entry<String, String> certificate : certificates.entrySet()) {
                if (hostOf(certificate.getValue()).equals(requestedHost)) {
                    CertificateMetadataDTO metadata = new CertificateMetadataDTO();
                    metadata.setAlias(certificate.getKey());
                    metadata.setEndpoint(certificate.getValue());
                    matches.add(metadata);
                }
            }
            return matches;
        });
        Mockito.when(certificateManager.getCertificateContent(ArgumentMatchers.eq(TENANT_ID),
                ArgumentMatchers.anyString())).thenAnswer(invocation -> new ByteArrayInputStream(
                ("certificate-of-" + invocation.getArgument(1)).getBytes(StandardCharsets.UTF_8)));
    }

    private void verifyImported(Map<String, String> certificates) throws Exception {

        for (Map.Entry<String, String> certificate : certificates.entrySet()) {
            String exportedContent = new String(Base64.encodeBase64(
                    ("certificate-of-" + certificate.getKey()).getBytes(StandardCharsets.UTF_8)),
                    StandardCharsets.UTF_8);
            Mockito.verify(apiProvider, Mockito.times(1)).addCertificate(PROVIDER, exportedContent,
                    certificate.getKey(), certificate.getValue());
        }
    }

    private static APIEndpointInfo additionalEndpoint(String name, String url) {

        Map<String, Object> config = new LinkedHashMap<>();
        Map<String, Object> production = new LinkedHashMap<>();
        production.put("url", url);
        config.put("endpoint_type", "http");
        config.put("production_endpoints", production);
        APIEndpointInfo endpoint = new APIEndpointInfo();
        endpoint.setId(name + "-id");
        endpoint.setName(name);
        endpoint.setDeploymentStage("PRODUCTION");
        endpoint.setEndpointConfig(config);
        return endpoint;
    }
}
