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

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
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
import org.wso2.carbon.apimgt.api.dto.CertificateMetadataDTO;
import org.wso2.carbon.apimgt.api.model.APIEndpointInfo;
import org.wso2.carbon.apimgt.api.model.Backend;
import org.wso2.carbon.apimgt.impl.certificatemgt.CertificateManagerImpl;
import org.wso2.carbon.apimgt.impl.importexport.APIImportExportException;
import org.wso2.carbon.apimgt.impl.importexport.ExportFormat;
import org.wso2.carbon.apimgt.impl.importexport.ImportExportConstants;
import org.wso2.carbon.apimgt.impl.importexport.utils.CommonUtil;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.APIDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.MCPServerDTO;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Unit tests for {@link ExportUtils#addEndpointCertificatesToArchive}. The certificates of an API's endpoint
 * configuration and of its additional endpoints are added to the archive.
 */
@RunWith(PowerMockRunner.class)
@PrepareForTest({CertificateManagerImpl.class})
public class ExportUtilsEndpointCertificatesTest {

    private static final int TENANT_ID = -1234;
    private static final String DEFAULT_URL = "https://default.example.com/v1";
    private static final String EXTRA1_URL = "https://extra1.example.com/v1";
    private static final String EXTRA2_URL = "https://extra2.example.com/v1";
    private static final String DEFAULT_ALIAS = "default_alias";
    private static final String EXTRA1_ALIAS = "extra1_alias";
    private static final String EXTRA2_ALIAS = "extra2_alias";

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    private final Map<String, String> certificateEndpoints = new LinkedHashMap<>();
    private final Map<String, byte[]> certificateContents = new HashMap<>();

    @Before
    public void init() throws Exception {

        CertificateManagerImpl certificateManager = Mockito.mock(CertificateManagerImpl.class);
        PowerMockito.mockStatic(CertificateManagerImpl.class);
        PowerMockito.when(CertificateManagerImpl.getInstance()).thenReturn(certificateManager);

        Mockito.when(certificateManager.getCertificates(ArgumentMatchers.eq(TENANT_ID), ArgumentMatchers.isNull(),
                ArgumentMatchers.anyString())).thenAnswer(invocation -> {
            String host = hostOf(invocation.getArgument(2));
            List<CertificateMetadataDTO> matches = new ArrayList<>();
            for (Map.Entry<String, String> entry : certificateEndpoints.entrySet()) {
                if (hostOf(entry.getValue()).equals(host)) {
                    CertificateMetadataDTO metadata = new CertificateMetadataDTO();
                    metadata.setAlias(entry.getKey());
                    metadata.setEndpoint(entry.getValue());
                    matches.add(metadata);
                }
            }
            return matches;
        });
        Mockito.when(certificateManager.getCertificateContent(ArgumentMatchers.eq(TENANT_ID),
                ArgumentMatchers.anyString())).thenAnswer(invocation -> {
            String alias = invocation.getArgument(1);
            byte[] content = certificateContents.containsKey(alias) ? certificateContents.get(alias)
                    : ("certificate-of-" + alias).getBytes(StandardCharsets.UTF_8);
            return new ByteArrayInputStream(content);
        });
    }

    // Certificates are matched by scheme://host, as in CertificateMgtDAO.
    private static String hostOf(String url) {

        return url.replaceFirst("^([^:/]+://[^:/]+).*$", "$1");
    }

    private void registerCertificate(String alias, String url) {

        certificateEndpoints.put(alias, url);
    }

    private static Map<String, Object> url(String url) {

        Map<String, Object> endpoint = new LinkedHashMap<>();
        endpoint.put("url", url);
        return endpoint;
    }

    private static Map<String, Object> productionConfig(String productionUrl) {

        Map<String, Object> config = new LinkedHashMap<>();
        config.put("endpoint_type", "http");
        config.put("production_endpoints", url(productionUrl));
        return config;
    }

    private static Map<String, Object> sandboxConfig(String sandboxUrl) {

        Map<String, Object> config = new LinkedHashMap<>();
        config.put("endpoint_type", "http");
        config.put("sandbox_endpoints", url(sandboxUrl));
        return config;
    }

    private static APIEndpointInfo endpoint(String name, String stage, Map<String, Object> config) {

        APIEndpointInfo endpoint = new APIEndpointInfo();
        endpoint.setId(name + "-id");
        endpoint.setName(name);
        endpoint.setDeploymentStage(stage);
        endpoint.setEndpointConfig(config);
        return endpoint;
    }

    private static APIDTOTypeWrapper api(Object endpointConfig) {

        APIDTO apiDto = new APIDTO();
        apiDto.setName("TestAPI");
        apiDto.setVersion("1.0.0");
        apiDto.setProvider("admin");
        apiDto.setEndpointConfig(endpointConfig);
        return new APIDTOTypeWrapper(apiDto);
    }

    private static APIDTOTypeWrapper mcpServer() {

        MCPServerDTO mcpServerDto = new MCPServerDTO();
        mcpServerDto.setName("TestMCPServer");
        mcpServerDto.setVersion("1.0.0");
        return new APIDTOTypeWrapper(mcpServerDto);
    }

    private static Backend backend(Map<String, Object> config) {

        Backend backend = new Backend();
        backend.setName("Default Backend");
        backend.setEndpointConfigFromMap(config);
        return backend;
    }

    private String newArchive() throws IOException {

        return temporaryFolder.newFolder().getAbsolutePath();
    }

    private static File certificatesDirectory(String archivePath) {

        return new File(archivePath + File.separator + ImportExportConstants.ENDPOINT_CERTIFICATES_DIRECTORY);
    }

    private static File certificatesFile(String archivePath) {

        return new File(certificatesDirectory(archivePath).getPath() + ImportExportConstants.ENDPOINTS_CERTIFICATE_FILE
                + ImportExportConstants.YAML_EXTENSION);
    }

    // java.io only: java.nio.file.Files cannot be reflectively opened by PowerMock's class loader on JDK 17+
    private static String readFile(File file) throws IOException {

        try (InputStream in = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[1024];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    /** Aliases in endpoint_certificates.yaml, in file order, duplicates kept. */
    private static List<String> exportedAliases(String archivePath) throws IOException {

        List<String> aliases = new ArrayList<>();
        File file = certificatesFile(archivePath);
        if (!file.exists()) {
            return aliases;
        }
        JsonArray data = JsonParser.parseString(CommonUtil.yamlToJson(readFile(file))).getAsJsonObject()
                .getAsJsonArray("data");
        for (JsonElement entry : data) {
            aliases.add(entry.getAsJsonObject().get(ImportExportConstants.ALIAS_JSON_KEY).getAsString());
        }
        return aliases;
    }

    private static List<String> exportedCertificateFiles(String archivePath) {

        List<String> names = new ArrayList<>();
        File[] files = certificatesDirectory(archivePath).listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.getName().endsWith(".crt")) {
                    names.add(file.getName());
                }
            }
        }
        Collections.sort(names);
        return names;
    }

    private static List<String> sorted(List<String> values) {

        List<String> copy = new ArrayList<>(values);
        Collections.sort(copy);
        return copy;
    }

    @Test
    public void testCertificatesOfAdditionalEndpointsAreExported() throws Exception {

        registerCertificate(DEFAULT_ALIAS, DEFAULT_URL);
        registerCertificate(EXTRA1_ALIAS, EXTRA1_URL);
        registerCertificate(EXTRA2_ALIAS, EXTRA2_URL);
        List<APIEndpointInfo> additionalEndpoints = Arrays.asList(
                endpoint("extra1", "PRODUCTION", productionConfig(EXTRA1_URL)),
                endpoint("extra2", "PRODUCTION", productionConfig(EXTRA2_URL)));
        String archivePath = newArchive();

        ExportUtils.addEndpointCertificatesToArchive(archivePath, api(productionConfig(DEFAULT_URL)),
                additionalEndpoints, null, TENANT_ID, ExportFormat.YAML);

        Assert.assertEquals(Arrays.asList(DEFAULT_ALIAS, EXTRA1_ALIAS, EXTRA2_ALIAS),
                sorted(exportedAliases(archivePath)));
        Assert.assertEquals(Arrays.asList(DEFAULT_ALIAS + ".crt", EXTRA1_ALIAS + ".crt", EXTRA2_ALIAS + ".crt"),
                exportedCertificateFiles(archivePath));
    }

    @Test
    public void testCertificatesOfSandboxAndMixedAdditionalEndpointsAreExported() throws Exception {

        String bothProductionUrl = "https://both-prod.example.com/v1";
        String bothSandboxUrl = "https://both-sbx.example.com/v1";
        registerCertificate(DEFAULT_ALIAS, DEFAULT_URL);
        registerCertificate(EXTRA1_ALIAS, EXTRA1_URL);
        registerCertificate("both_prod_alias", bothProductionUrl);
        registerCertificate("both_sbx_alias", bothSandboxUrl);
        Map<String, Object> bothStages = productionConfig(bothProductionUrl);
        bothStages.put("sandbox_endpoints", url(bothSandboxUrl));
        List<APIEndpointInfo> additionalEndpoints = Arrays.asList(
                endpoint("extra1", "SANDBOX", sandboxConfig(EXTRA1_URL)),
                endpoint("both", "PRODUCTION", bothStages));
        String archivePath = newArchive();

        ExportUtils.addEndpointCertificatesToArchive(archivePath, api(productionConfig(DEFAULT_URL)),
                additionalEndpoints, null, TENANT_ID, ExportFormat.YAML);

        Assert.assertEquals(Arrays.asList("both_prod_alias", "both_sbx_alias", DEFAULT_ALIAS, EXTRA1_ALIAS),
                sorted(exportedAliases(archivePath)));
    }

    @Test
    public void testAdditionalEndpointWithTheDefaultUrlIsExportedOnce() throws Exception {

        registerCertificate(DEFAULT_ALIAS, DEFAULT_URL);
        List<APIEndpointInfo> additionalEndpoints = Collections.singletonList(
                endpoint("copy", "PRODUCTION", productionConfig(DEFAULT_URL)));
        String archivePath = newArchive();

        ExportUtils.addEndpointCertificatesToArchive(archivePath, api(productionConfig(DEFAULT_URL)),
                additionalEndpoints, null, TENANT_ID, ExportFormat.YAML);

        Assert.assertEquals(Collections.singletonList(DEFAULT_ALIAS), exportedAliases(archivePath));
    }

    @Test
    public void testAdditionalEndpointOnTheDefaultHostIsExported() throws Exception {

        // Same host as the default endpoint, so the default alias can be listed more than once.
        registerCertificate(DEFAULT_ALIAS, DEFAULT_URL);
        registerCertificate(EXTRA1_ALIAS, EXTRA1_URL);
        List<APIEndpointInfo> additionalEndpoints = Arrays.asList(
                endpoint("sameHost", "PRODUCTION", productionConfig("https://default.example.com/v2")),
                endpoint("extra1", "PRODUCTION", productionConfig(EXTRA1_URL)));
        String archivePath = newArchive();

        ExportUtils.addEndpointCertificatesToArchive(archivePath, api(productionConfig(DEFAULT_URL)),
                additionalEndpoints, null, TENANT_ID, ExportFormat.YAML);

        List<String> aliases = exportedAliases(archivePath);
        Assert.assertTrue(aliases.contains(DEFAULT_ALIAS));
        Assert.assertTrue(aliases.contains(EXTRA1_ALIAS));
        Assert.assertEquals(Arrays.asList(DEFAULT_ALIAS + ".crt", EXTRA1_ALIAS + ".crt"),
                exportedCertificateFiles(archivePath));
    }

    @Test
    public void testSameCertificateUnderSeveralAliasesIsExportedForEachAlias() throws Exception {

        byte[] sharedCertificate = "one-certificate-for-all-endpoints".getBytes(StandardCharsets.UTF_8);
        registerCertificate(DEFAULT_ALIAS, DEFAULT_URL);
        registerCertificate(EXTRA1_ALIAS, EXTRA1_URL);
        registerCertificate(EXTRA2_ALIAS, EXTRA2_URL);
        certificateContents.put(DEFAULT_ALIAS, sharedCertificate);
        certificateContents.put(EXTRA1_ALIAS, sharedCertificate);
        certificateContents.put(EXTRA2_ALIAS, sharedCertificate);
        List<APIEndpointInfo> additionalEndpoints = Arrays.asList(
                endpoint("extra1", "PRODUCTION", productionConfig(EXTRA1_URL)),
                endpoint("extra2", "PRODUCTION", productionConfig(EXTRA2_URL)));
        String archivePath = newArchive();

        ExportUtils.addEndpointCertificatesToArchive(archivePath, api(productionConfig(DEFAULT_URL)),
                additionalEndpoints, null, TENANT_ID, ExportFormat.YAML);

        Assert.assertEquals(Arrays.asList(DEFAULT_ALIAS, EXTRA1_ALIAS, EXTRA2_ALIAS),
                sorted(exportedAliases(archivePath)));
        String defaultFile = readFile(new File(certificatesDirectory(archivePath), DEFAULT_ALIAS + ".crt"));
        Assert.assertEquals(defaultFile, readFile(new File(certificatesDirectory(archivePath), EXTRA1_ALIAS + ".crt")));
        Assert.assertEquals(defaultFile, readFile(new File(certificatesDirectory(archivePath), EXTRA2_ALIAS + ".crt")));
    }

    @Test
    public void testAdditionalEndpointWithoutCertificateAddsNothing() throws Exception {

        registerCertificate(DEFAULT_ALIAS, DEFAULT_URL);
        List<APIEndpointInfo> additionalEndpoints = Collections.singletonList(
                endpoint("noCert", "PRODUCTION", productionConfig("https://no-cert.example.com/v1")));
        String archivePath = newArchive();

        ExportUtils.addEndpointCertificatesToArchive(archivePath, api(productionConfig(DEFAULT_URL)),
                additionalEndpoints, null, TENANT_ID, ExportFormat.YAML);

        Assert.assertEquals(Collections.singletonList(DEFAULT_ALIAS), exportedAliases(archivePath));
        Assert.assertEquals(Collections.singletonList(DEFAULT_ALIAS + ".crt"), exportedCertificateFiles(archivePath));
    }

    @Test
    public void testAdditionalEndpointCertificatesAreExportedWhenEndpointConfigIsEmpty() throws Exception {

        registerCertificate(EXTRA1_ALIAS, EXTRA1_URL);
        registerCertificate(EXTRA2_ALIAS, EXTRA2_URL);
        List<APIEndpointInfo> additionalEndpoints = Arrays.asList(
                endpoint("extra1", "PRODUCTION", productionConfig(EXTRA1_URL)),
                endpoint("extra2", "SANDBOX", sandboxConfig(EXTRA2_URL)));
        String archivePath = newArchive();

        ExportUtils.addEndpointCertificatesToArchive(archivePath, api(null), additionalEndpoints, null, TENANT_ID,
                ExportFormat.YAML);

        Assert.assertEquals(Arrays.asList(EXTRA1_ALIAS, EXTRA2_ALIAS), sorted(exportedAliases(archivePath)));
    }

    @Test
    public void testLoadBalancedAndFailoverEndpointCertificatesAreExported() throws Exception {

        Map<String, Object> config = new LinkedHashMap<>();
        config.put("endpoint_type", "load_balance");
        config.put("production_endpoints", Arrays.asList(url("https://lb1.example.com/v1"),
                url("https://lb2.example.com/v1")));
        config.put("sandbox_endpoints", Collections.singletonList(url("https://lb-sbx.example.com/v1")));
        config.put("production_failovers", Collections.singletonList(url("https://fo-prod.example.com/v1")));
        config.put("sandbox_failovers", Collections.singletonList(url("https://fo-sbx.example.com/v1")));
        registerCertificate("lb1_alias", "https://lb1.example.com/v1");
        registerCertificate("lb2_alias", "https://lb2.example.com/v1");
        registerCertificate("lb_sbx_alias", "https://lb-sbx.example.com/v1");
        registerCertificate("fo_prod_alias", "https://fo-prod.example.com/v1");
        registerCertificate("fo_sbx_alias", "https://fo-sbx.example.com/v1");
        registerCertificate("unrelated_alias", "https://unrelated.example.com/v1");
        List<String> expected = Arrays.asList("fo_prod_alias", "fo_sbx_alias", "lb1_alias", "lb2_alias",
                "lb_sbx_alias");

        String fourArgArchive = newArchive();
        ExportUtils.addEndpointCertificatesToArchive(fourArgArchive, api(config), TENANT_ID, ExportFormat.YAML);
        String nullListArchive = newArchive();
        ExportUtils.addEndpointCertificatesToArchive(nullListArchive, api(config), null, null, TENANT_ID,
                ExportFormat.YAML);
        String emptyListArchive = newArchive();
        ExportUtils.addEndpointCertificatesToArchive(emptyListArchive, api(config),
                Collections.<APIEndpointInfo>emptyList(), null, TENANT_ID, ExportFormat.YAML);

        Assert.assertEquals(expected, sorted(exportedAliases(fourArgArchive)));
        Assert.assertEquals(expected, sorted(exportedAliases(nullListArchive)));
        Assert.assertEquals(expected, sorted(exportedAliases(emptyListArchive)));
        Assert.assertEquals(exportedCertificateFiles(fourArgArchive), exportedCertificateFiles(nullListArchive));
        Assert.assertEquals(exportedCertificateFiles(fourArgArchive), exportedCertificateFiles(emptyListArchive));
    }

    @Test
    public void testNullAdditionalEndpointsAndNullConfigsAreSkipped() throws Exception {

        registerCertificate(DEFAULT_ALIAS, DEFAULT_URL);
        registerCertificate(EXTRA1_ALIAS, EXTRA1_URL);
        List<APIEndpointInfo> additionalEndpoints = Arrays.asList(null, endpoint("noConfig", "PRODUCTION", null),
                endpoint("extra1", "PRODUCTION", productionConfig(EXTRA1_URL)));
        String archivePath = newArchive();

        ExportUtils.addEndpointCertificatesToArchive(archivePath, api(productionConfig(DEFAULT_URL)),
                additionalEndpoints, null, TENANT_ID, ExportFormat.YAML);

        Assert.assertEquals(Arrays.asList(DEFAULT_ALIAS, EXTRA1_ALIAS), sorted(exportedAliases(archivePath)));
    }

    @Test
    public void testFourArgumentOverloadExportsOnlyTheEndpointConfigCertificates() throws Exception {

        registerCertificate(DEFAULT_ALIAS, DEFAULT_URL);
        registerCertificate(EXTRA1_ALIAS, EXTRA1_URL);
        String archivePath = newArchive();

        ExportUtils.addEndpointCertificatesToArchive(archivePath, api(productionConfig(DEFAULT_URL)), TENANT_ID,
                ExportFormat.YAML);

        Assert.assertEquals(Collections.singletonList(DEFAULT_ALIAS), exportedAliases(archivePath));
    }

    @Test
    public void testNoEndpointConfigAndNoAdditionalEndpointsExportsNothing() throws Exception {

        registerCertificate(DEFAULT_ALIAS, DEFAULT_URL);
        String nullListArchive = newArchive();
        String emptyListArchive = newArchive();

        ExportUtils.addEndpointCertificatesToArchive(nullListArchive, api(null), null, null, TENANT_ID,
                ExportFormat.YAML);
        ExportUtils.addEndpointCertificatesToArchive(emptyListArchive, api(null),
                Collections.<APIEndpointInfo>emptyList(), null, TENANT_ID, ExportFormat.YAML);

        Assert.assertTrue(certificatesDirectory(nullListArchive).isDirectory());
        Assert.assertFalse(certificatesFile(nullListArchive).exists());
        Assert.assertTrue(exportedCertificateFiles(nullListArchive).isEmpty());
        Assert.assertFalse(certificatesFile(emptyListArchive).exists());
    }

    @Test
    public void testCertificatesOfMcpServerBackendsAreExported() throws Exception {

        registerCertificate(DEFAULT_ALIAS, DEFAULT_URL);
        registerCertificate(EXTRA1_ALIAS, EXTRA1_URL);
        registerCertificate(EXTRA2_ALIAS, EXTRA2_URL);
        Map<String, Object> config = productionConfig(EXTRA1_URL);
        config.put("sandbox_endpoints", url(EXTRA2_URL));
        String archivePath = newArchive();

        ExportUtils.addEndpointCertificatesToArchive(archivePath, mcpServer(), null,
                Collections.singletonList(backend(config)), TENANT_ID, ExportFormat.YAML);

        Assert.assertEquals(Arrays.asList(EXTRA1_ALIAS, EXTRA2_ALIAS), sorted(exportedAliases(archivePath)));
        Assert.assertEquals(Arrays.asList(EXTRA1_ALIAS + ".crt", EXTRA2_ALIAS + ".crt"),
                exportedCertificateFiles(archivePath));
    }

    @Test
    public void testMcpServerBackendsWithoutEndpointConfigAreSkipped() throws Exception {

        registerCertificate(EXTRA1_ALIAS, EXTRA1_URL);
        String archivePath = newArchive();

        ExportUtils.addEndpointCertificatesToArchive(archivePath, mcpServer(), null,
                Arrays.asList(null, backend(null)), TENANT_ID, ExportFormat.YAML);

        Assert.assertFalse(certificatesFile(archivePath).exists());
        Assert.assertTrue(exportedCertificateFiles(archivePath).isEmpty());
    }

    private void assertAliasIsRejected(String alias) throws Exception {

        registerCertificate(alias, DEFAULT_URL);
        String archivePath = newArchive();
        try {
            ExportUtils.addEndpointCertificatesToArchive(archivePath, api(productionConfig(DEFAULT_URL)), null, null,
                    TENANT_ID, ExportFormat.YAML);
            Assert.fail("Certificate alias " + alias + " should have been rejected");
        } catch (APIImportExportException e) {
            Assert.assertTrue(e.getMessage().contains("Invalid certificate alias"));
        }
        // no certificate file is written for a rejected alias
        Assert.assertTrue(exportedCertificateFiles(archivePath).isEmpty());
    }

    @Test
    public void testAliasWithForwardSlashIsRejected() throws Exception {

        assertAliasIsRejected("../../outside");
    }

    @Test
    public void testAliasWithBackslashIsRejected() throws Exception {

        assertAliasIsRejected("..\\outside");
    }

    @Test
    public void testNullAliasIsRejected() throws Exception {

        assertAliasIsRejected(null);
    }
}
