/*
 * Copyright (c) 2026, WSO2 LLC. (https://www.wso2.com).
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

package org.wso2.carbon.apimgt.rest.api.service.catalog.impl;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PowerMockIgnore;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.core.classloader.annotations.SuppressStaticInitializationFor;
import org.powermock.modules.junit4.PowerMockRunner;
import org.powermock.reflect.Whitebox;
import org.wso2.carbon.apimgt.api.APIDefinitionValidationResponse;
import org.wso2.carbon.apimgt.api.APIManagementException;
import org.wso2.carbon.apimgt.api.ExceptionCodes;
import org.wso2.carbon.apimgt.api.model.ServiceEntry;
import org.wso2.carbon.apimgt.impl.ServiceCatalogImpl;
import org.wso2.carbon.apimgt.impl.dao.ServiceCatalogDAO;
import org.wso2.carbon.apimgt.impl.utils.APIMWSDLReader;
import org.wso2.carbon.apimgt.impl.utils.APIUtil;
import org.wso2.carbon.apimgt.impl.utils.AsyncApiParserImplUtil;
import org.wso2.carbon.apimgt.impl.wsdl.model.WSDLValidationResponse;
import org.wso2.carbon.apimgt.rest.api.common.RestApiCommonUtil;
import org.wso2.carbon.apimgt.rest.api.service.catalog.dto.ErrorDTO;
import org.wso2.carbon.apimgt.rest.api.service.catalog.dto.ServiceInfoListDTO;
import org.wso2.carbon.apimgt.rest.api.util.exception.BadRequestException;
import org.wso2.carbon.apimgt.rest.api.util.exception.InternalServerErrorException;
import org.wso2.carbon.apimgt.spec.parser.definitions.AsyncApiParserUtil;
import org.wso2.carbon.apimgt.spec.parser.definitions.OASParserUtil;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.ws.rs.core.Response;

/**
 * Tests for importing a service archive through {@link ServicesApiServiceImpl#importService}.
 * Each test also checks that the temporary directory the archive was extracted into is removed.
 */
@RunWith(PowerMockRunner.class)
@PrepareForTest({RestApiCommonUtil.class, APIUtil.class, ServiceCatalogDAO.class, OASParserUtil.class,
        AsyncApiParserUtil.class, AsyncApiParserImplUtil.class, APIMWSDLReader.class})
@SuppressStaticInitializationFor({"org.wso2.carbon.apimgt.impl.utils.APIUtil",
        "org.wso2.carbon.apimgt.impl.dao.ServiceCatalogDAO"})
@PowerMockIgnore({"javax.management.*", "javax.net.ssl.*", "javax.xml.*", "org.xml.*", "org.w3c.*",
        "com.sun.org.apache.xerces.*"})
public class ServicesApiServiceImplImportTest {

    private static final String USERNAME = "admin";
    private static final int TENANT_ID = -1234;
    private static final String SERVICE_KEY = "PizzaShack-1.0.0";

    // ServicesApiServiceImpl keeps a single ServiceCatalogImpl for the class, which takes its DAO from
    // ServiceCatalogDAO.getInstance() when created. The same DAO mock is therefore used for every test.
    private static final ServiceCatalogDAO catalogDAO = Mockito.mock(ServiceCatalogDAO.class);

    private String originalTmpDir;
    private File tmpDir;
    private ServicesApiServiceImpl servicesApiService;

    @Before
    public void setUp() throws Exception {
        originalTmpDir = System.getProperty("java.io.tmpdir");
        tmpDir = new File(originalTmpDir, "service-import-" + UUID.randomUUID());
        Assert.assertTrue(tmpDir.mkdirs());
        System.setProperty("java.io.tmpdir", tmpDir.getAbsolutePath());

        PowerMockito.mockStatic(RestApiCommonUtil.class);
        PowerMockito.when(RestApiCommonUtil.getLoggedInUsername()).thenReturn(USERNAME);
        PowerMockito.when(RestApiCommonUtil.getLoggedInUserTenantDomain()).thenReturn("carbon.super");
        PowerMockito.mockStatic(APIUtil.class);
        PowerMockito.when(APIUtil.getTenantId(USERNAME)).thenReturn(TENANT_ID);
        PowerMockito.mockStatic(ServiceCatalogDAO.class);
        PowerMockito.when(ServiceCatalogDAO.getInstance()).thenReturn(catalogDAO);
        PowerMockito.mockStatic(OASParserUtil.class);
        PowerMockito.mockStatic(AsyncApiParserUtil.class);
        PowerMockito.mockStatic(AsyncApiParserImplUtil.class);
        PowerMockito.mockStatic(APIMWSDLReader.class);
        Mockito.reset(catalogDAO);
        Whitebox.setInternalState(ServiceCatalogImpl.class, "hashingAlgorithm", "MD5");

        servicesApiService = new ServicesApiServiceImpl();
    }

    @After
    public void tearDown() throws IOException {
        System.setProperty("java.io.tmpdir", originalTmpDir);
        org.apache.commons.io.FileUtils.deleteDirectory(tmpDir);
    }

    @Test
    public void testImportServiceWithoutOverwrite() throws Exception {
        mockOpenAPIValidation(true);
        ServiceEntry imported = serviceEntry();
        Mockito.when(catalogDAO.importServices(ArgumentMatchers.anyList(), ArgumentMatchers.eq(TENANT_ID),
                ArgumentMatchers.eq(USERNAME), ArgumentMatchers.eq(false)))
                .thenReturn(Collections.singletonList(imported));
        Mockito.when(catalogDAO.getServiceByKey(SERVICE_KEY, TENANT_ID)).thenReturn(imported);

        Response response = servicesApiService.importService(serviceArchive("OAS3"), null, false, null,
                null);

        Assert.assertEquals(200, response.getStatus());
        ServiceInfoListDTO serviceInfoList = (ServiceInfoListDTO) response.getEntity();
        Assert.assertEquals(1, serviceInfoList.getList().size());
        Assert.assertEquals(SERVICE_KEY, serviceInfoList.getList().get(0).getKey());
        assertTempDirRemoved();
    }

    @Test
    public void testImportServiceWithMatchingVerifier() throws Exception {
        mockOpenAPIValidation(true);
        ServiceEntry existing = serviceEntry();
        existing.setMd5("existing-md5");
        Mockito.when(catalogDAO.getServiceByKey(SERVICE_KEY, TENANT_ID)).thenReturn(existing);
        Mockito.when(catalogDAO.importServices(ArgumentMatchers.anyList(), ArgumentMatchers.eq(TENANT_ID),
                ArgumentMatchers.eq(USERNAME), ArgumentMatchers.eq(true)))
                .thenReturn(Collections.singletonList(existing));

        Response response = servicesApiService.importService(serviceArchive("OAS3"), null, true,
                verifier("existing-md5"), null);

        Assert.assertEquals(200, response.getStatus());
        assertTempDirRemoved();
    }

    @Test
    public void testImportServiceWithMismatchingVerifier() throws Exception {
        mockOpenAPIValidation(true);
        ServiceEntry existing = serviceEntry();
        existing.setMd5("existing-md5");
        Mockito.when(catalogDAO.getServiceByKey(SERVICE_KEY, TENANT_ID)).thenReturn(existing);

        Response response = servicesApiService.importService(serviceArchive("OAS3"), null, true,
                verifier("other-md5"), null);

        Assert.assertEquals(400, response.getStatus());
        Assert.assertTrue(((ErrorDTO) response.getEntity()).getDescription().contains("verifier validation"));
        Mockito.verify(catalogDAO, Mockito.never()).importServices(ArgumentMatchers.anyList(),
                ArgumentMatchers.anyInt(), ArgumentMatchers.anyString(), ArgumentMatchers.anyBoolean());
        assertTempDirRemoved();
    }

    @Test
    public void testImportServiceWithInvalidDefinition() throws Exception {
        mockOpenAPIValidation(false);

        Response response = servicesApiService.importService(serviceArchive("OAS3"), null, false, null,
                null);

        Assert.assertEquals(400, response.getStatus());
        Assert.assertTrue(((ErrorDTO) response.getEntity()).getMoreInfo().contains(SERVICE_KEY));
        Mockito.verify(catalogDAO, Mockito.never()).importServices(ArgumentMatchers.anyList(),
                ArgumentMatchers.anyInt(), ArgumentMatchers.anyString(), ArgumentMatchers.anyBoolean());
        assertTempDirRemoved();
    }

    @Test
    public void testImportServiceWithAsyncAPIDefinition() throws Exception {
        PowerMockito.when(AsyncApiParserUtil.validateAsyncAPISpecification(ArgumentMatchers.anyString(),
                ArgumentMatchers.eq(true), ArgumentMatchers.any())).thenReturn(validationResponse(true));
        Mockito.when(catalogDAO.importServices(ArgumentMatchers.anyList(), ArgumentMatchers.anyInt(),
                ArgumentMatchers.anyString(), ArgumentMatchers.anyBoolean())).thenReturn(Collections.emptyList());

        Response response = servicesApiService.importService(serviceArchive("ASYNC_API"), null, false,
                null, null);

        Assert.assertEquals(200, response.getStatus());
        Mockito.verify(catalogDAO).importServices(ArgumentMatchers.anyList(), ArgumentMatchers.eq(TENANT_ID),
                ArgumentMatchers.eq(USERNAME), ArgumentMatchers.eq(false));
        assertTempDirRemoved();
    }

    @Test
    public void testImportServiceWithWSDLDefinition() throws Exception {
        WSDLValidationResponse wsdlValidationResponse = new WSDLValidationResponse();
        wsdlValidationResponse.setValid(true);
        PowerMockito.when(APIMWSDLReader.validateWSDLFile(ArgumentMatchers.any(byte[].class)))
                .thenReturn(wsdlValidationResponse);
        Mockito.when(catalogDAO.importServices(ArgumentMatchers.anyList(), ArgumentMatchers.anyInt(),
                ArgumentMatchers.anyString(), ArgumentMatchers.anyBoolean())).thenReturn(Collections.emptyList());

        Response response = servicesApiService.importService(serviceArchive("WSDL1"), null, false, null,
                null);

        Assert.assertEquals(200, response.getStatus());
        assertTempDirRemoved();
    }

    @Test
    public void testImportServiceWhenExistingServiceCannotBeUpdated() throws Exception {
        mockOpenAPIValidation(true);
        Mockito.when(catalogDAO.importServices(ArgumentMatchers.anyList(), ArgumentMatchers.anyInt(),
                ArgumentMatchers.anyString(), ArgumentMatchers.anyBoolean())).thenReturn(null);

        try {
            servicesApiService.importService(serviceArchive("OAS3"), null, true, null, null);
            Assert.fail("Expected a BadRequestException");
        } catch (BadRequestException e) {
            // expected
        }
        assertTempDirRemoved();
    }

    @Test
    public void testImportServiceWithoutOverwriteWhenServiceExists() throws Exception {
        mockOpenAPIValidation(true);
        Mockito.when(catalogDAO.importServices(ArgumentMatchers.anyList(), ArgumentMatchers.anyInt(),
                ArgumentMatchers.anyString(), ArgumentMatchers.anyBoolean()))
                .thenThrow(new APIManagementException("exists",
                        ExceptionCodes.SERVICE_IMPORT_FAILED_WITHOUT_OVERWRITE));

        try {
            servicesApiService.importService(serviceArchive("OAS3"), null, false, null, null);
            Assert.fail("Expected a BadRequestException");
        } catch (BadRequestException e) {
            // expected
        }
        assertTempDirRemoved();
    }

    @Test
    public void testImportServiceWhenCatalogFails() throws Exception {
        mockOpenAPIValidation(true);
        Mockito.when(catalogDAO.importServices(ArgumentMatchers.anyList(), ArgumentMatchers.anyInt(),
                ArgumentMatchers.anyString(), ArgumentMatchers.anyBoolean()))
                .thenThrow(new APIManagementException("db error", ExceptionCodes.INTERNAL_ERROR));

        try {
            servicesApiService.importService(serviceArchive("OAS3"), null, false, null, null);
            Assert.fail("Expected an InternalServerErrorException");
        } catch (InternalServerErrorException e) {
            // expected
        }
        assertTempDirRemoved();
    }

    @Test
    public void testImportServiceWithInvalidArchive() {
        InputStream notAZip = new ByteArrayInputStream("not a zip".getBytes(StandardCharsets.UTF_8));

        try {
            servicesApiService.importService(notAZip, null, false, null, null);
            Assert.fail("Expected an APIManagementException");
        } catch (APIManagementException e) {
            // expected
        }
        assertTempDirRemoved();
    }

    private void mockOpenAPIValidation(boolean valid) throws APIManagementException {
        PowerMockito.when(OASParserUtil.validateAPIDefinition(ArgumentMatchers.anyString(),
                ArgumentMatchers.eq(true), ArgumentMatchers.any())).thenReturn(validationResponse(valid));
    }

    private static APIDefinitionValidationResponse validationResponse(boolean valid) {
        APIDefinitionValidationResponse response = new APIDefinitionValidationResponse();
        response.setValid(valid);
        return response;
    }

    private static ServiceEntry serviceEntry() {
        ServiceEntry service = new ServiceEntry();
        service.setUuid(UUID.randomUUID().toString());
        service.setName("PizzaShack");
        service.setVersion("1.0.0");
        service.setServiceKey(SERVICE_KEY);
        return service;
    }

    private static String verifier(String md5) {
        return "[{\"key\":\"" + SERVICE_KEY + "\",\"md5\":\"" + md5 + "\"}]";
    }

    /**
     * Builds a service archive holding one service with the given definition type.
     */
    private static InputStream serviceArchive(String definitionType) throws IOException {
        String metadata = "name: PizzaShack\n" +
                "version: 1.0.0\n" +
                "serviceKey: " + SERVICE_KEY + "\n" +
                "serviceUrl: http://localhost/pizzashack\n" +
                "definitionType: " + definitionType + "\n";
        String definition = "openapi: 3.0.1\ninfo:\n  title: PizzaShack\n  version: 1.0.0\npaths: {}\n";
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            addEntry(zip, "PizzaShack/metadata.yaml", metadata);
            addEntry(zip, "PizzaShack/definition.yaml", definition);
        }
        return new ByteArrayInputStream(bytes.toByteArray());
    }

    private static void addEntry(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private void assertTempDirRemoved() {
        String[] leftOver = tmpDir.list();
        Assert.assertNotNull(leftOver);
        Assert.assertEquals("The extracted archive should be removed after the import",
                Collections.<String>emptyList(), java.util.Arrays.asList(leftOver));
    }
}
