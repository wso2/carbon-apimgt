/*
 * Copyright (c) 2026, WSO2 LLC. (http://www.wso2.org) All Rights Reserved.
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
package org.wso2.carbon.apimgt.rest.api.publisher.v1.common.mappings;

import org.apache.commons.io.FileUtils;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PowerMockIgnore;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;
import org.powermock.reflect.Whitebox;
import org.wso2.carbon.apimgt.api.APIManagementException;
import org.wso2.carbon.apimgt.api.APIProvider;
import org.wso2.carbon.apimgt.api.model.API;
import org.wso2.carbon.apimgt.api.model.APIIdentifier;
import org.wso2.carbon.apimgt.api.model.APIProduct;
import org.wso2.carbon.apimgt.api.model.APIProductIdentifier;
import org.wso2.carbon.apimgt.api.model.ApiTypeWrapper;
import org.wso2.carbon.apimgt.api.model.ResourceFile;
import org.wso2.carbon.apimgt.impl.APIConstants;
import org.wso2.carbon.apimgt.impl.importexport.ImportExportConstants;
import org.wso2.carbon.apimgt.rest.api.common.RestApiCommonUtil;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * Tests for importing the thumbnail of an API or API Product from an extracted archive.
 */
@RunWith(PowerMockRunner.class)
@PrepareForTest({RestApiCommonUtil.class})
@PowerMockIgnore({"javax.management.*", "javax.net.ssl.*", "javax.xml.*", "org.xml.*", "org.w3c.*"})
public class ImportUtilsThumbnailTest {

    private static final String TENANT_DOMAIN = "carbon.super";
    private static final String API_UUID = "a1b2c3d4-api";
    private static final String API_PRODUCT_UUID = "a1b2c3d4-product";

    private static final byte[] PNG = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00};
    private static final byte[] GIF = {0x47, 0x49, 0x46, 0x38, 0x39, 0x61};
    private static final byte[] BMP = {0x42, 0x4D, 0x00, 0x00};
    private static final byte[] WEBP = {0x52, 0x49, 0x46, 0x46, 0x00, 0x00, 0x00, 0x00, 0x57, 0x45, 0x42, 0x50};
    private static final byte[] RIFF_NOT_WEBP = {0x52, 0x49, 0x46, 0x46, 0x00, 0x00, 0x00, 0x00, 0x57, 0x41, 0x56,
            0x45};

    private File archiveDirectory;
    private APIProvider apiProvider;

    @Before
    public void setUp() throws IOException {

        PowerMockito.mockStatic(RestApiCommonUtil.class);
        PowerMockito.when(RestApiCommonUtil.getLoggedInUserTenantDomain()).thenReturn(TENANT_DOMAIN);
        apiProvider = Mockito.mock(APIProvider.class);
        archiveDirectory = new File(System.getProperty("java.io.tmpdir"), "thumbnail-import-" + UUID.randomUUID());
        Assert.assertTrue(new File(archiveDirectory, ImportExportConstants.IMAGE_FILE_LOCATION).mkdirs());
    }

    @After
    public void tearDown() {

        FileUtils.deleteQuietly(archiveDirectory);
    }

    @Test
    public void testPngThumbnailIsImported() throws Exception {

        assertImportedAs("icon.png", PNG, "image/png");
    }

    @Test
    public void testJpegThumbnailIsImported() throws Exception {

        assertImportedAs("icon.jpg", JPEG, "image/jpeg");
    }

    @Test
    public void testGifThumbnailIsImported() throws Exception {

        assertImportedAs("icon.gif", GIF, "image/gif");
    }

    @Test
    public void testBmpThumbnailIsImported() throws Exception {

        assertImportedAs("icon.bmp", BMP, "image/bmp");
    }

    @Test
    public void testWebpThumbnailIsImported() throws Exception {

        assertImportedAs("icon.webp", WEBP, "image/webp");
    }

    @Test
    public void testJsonIconIsImported() throws Exception {

        assertImportedAs("icon", "{\"key\":\"value\"}".getBytes(StandardCharsets.UTF_8),
                APIConstants.APPLICATION_JSON_MEDIA_TYPE);
    }

    @Test
    public void testMediaTypeIsTakenFromContentNotFileName() throws Exception {

        // A PNG stored with a misleading extension is still recognised as a PNG
        assertImportedAs("icon.svg", PNG, "image/png");
    }

    @Test
    public void testSvgThumbnailIsSkipped() throws Exception {

        assertSkipped("icon.svg", "<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>"
                .getBytes(StandardCharsets.UTF_8));
    }

    @Test
    public void testJsonArrayIsSkipped() throws Exception {

        assertSkipped("icon.json", "[1, 2, 3]".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    public void testRiffContainerThatIsNotWebpIsSkipped() throws Exception {

        assertSkipped("icon.webp", RIFF_NOT_WEBP);
    }

    @Test
    public void testContentShorterThanSignatureIsSkipped() throws Exception {

        assertSkipped("icon.png", new byte[]{(byte) 0x89});
    }

    @Test
    public void testEmptyFileIsSkipped() throws Exception {

        assertSkipped("icon.png", new byte[0]);
    }

    @Test
    public void testSupportedThumbnailIsImportedAfterUnsupportedOne() throws Exception {

        writeImage("a-icon.svg", "<svg></svg>".getBytes(StandardCharsets.UTF_8));
        writeImage("b-icon.png", PNG);

        addThumbnailImage(apiWrapper());

        ArgumentCaptor<ResourceFile> captor = ArgumentCaptor.forClass(ResourceFile.class);
        Mockito.verify(apiProvider, Mockito.times(1))
                .setThumbnailToAPI(ArgumentMatchers.eq(API_UUID), captor.capture(), ArgumentMatchers.eq(TENANT_DOMAIN));
        Assert.assertEquals("image/png", captor.getValue().getContentType());
    }

    @Test
    public void testOnlyFirstSupportedThumbnailIsImported() throws Exception {

        writeImage("a-icon.png", PNG);
        writeImage("b-icon.jpg", JPEG);

        addThumbnailImage(apiWrapper());

        Mockito.verify(apiProvider, Mockito.times(1)).setThumbnailToAPI(ArgumentMatchers.eq(API_UUID),
                ArgumentMatchers.any(ResourceFile.class), ArgumentMatchers.eq(TENANT_DOMAIN));
    }

    @Test
    public void testApiProductThumbnailIsImported() throws Exception {

        writeImage("icon.png", PNG);
        APIProduct apiProduct = new APIProduct(new APIProductIdentifier("admin", "PizzaProduct", "1.0.0"));
        apiProduct.setUuid(API_PRODUCT_UUID);

        addThumbnailImage(new ApiTypeWrapper(apiProduct));

        ArgumentCaptor<ResourceFile> captor = ArgumentCaptor.forClass(ResourceFile.class);
        Mockito.verify(apiProvider).setThumbnailToAPI(ArgumentMatchers.eq(API_PRODUCT_UUID), captor.capture(),
                ArgumentMatchers.eq(TENANT_DOMAIN));
        Assert.assertEquals("image/png", captor.getValue().getContentType());
    }

    @Test
    public void testDirectoryInImageFolderIsSkipped() throws Exception {

        // A sub-directory is not a thumbnail candidate and must neither fail the import nor stop the scan
        Assert.assertTrue(new File(imageFolder(), "icon.png").mkdirs());
        writeImage("real-icon.png", PNG);

        addThumbnailImage(apiWrapper());

        Mockito.verify(apiProvider, Mockito.times(1)).setThumbnailToAPI(ArgumentMatchers.eq(API_UUID),
                ArgumentMatchers.any(ResourceFile.class), ArgumentMatchers.eq(TENANT_DOMAIN));
    }

    @Test
    public void testUnreadableImageFileFailsTheImport() throws Exception {

        // A file that is gone by the time it is read (for example removed after the image folder was listed).
        // This fails the read regardless of the user the tests run as, unlike removing read permission, which
        // root ignores
        File missing = new File(imageFolder(), "icon.png");
        Assert.assertFalse(missing.exists());

        try {
            Whitebox.invokeMethod(ImportUtils.class, "updateWithThumbnail", missing, apiWrapper(), apiProvider);
            Assert.fail("Reading an unreadable thumbnail file should fail the import");
        } catch (APIManagementException e) {
            Assert.assertTrue(e.getMessage().contains("Failed to read the image file"));
            Assert.assertTrue(e.getCause() instanceof IOException);
        }
        Mockito.verifyZeroInteractions(apiProvider);
    }

    @Test
    public void testOversizedThumbnailIsSkipped() throws Exception {

        // One byte over the 1 MB ceiling, with a valid PNG signature so only the size check can reject it
        byte[] oversized = new byte[1024 * 1024 + 1];
        System.arraycopy(PNG, 0, oversized, 0, PNG.length);

        assertSkipped("icon.png", oversized);
    }

    @Test
    public void testMissingImageFolderIsIgnored() throws Exception {

        FileUtils.deleteDirectory(imageFolder());

        addThumbnailImage(apiWrapper());

        Mockito.verifyZeroInteractions(apiProvider);
    }

    private void assertImportedAs(String fileName, byte[] content, String expectedMediaType) throws Exception {

        writeImage(fileName, content);

        addThumbnailImage(apiWrapper());

        ArgumentCaptor<ResourceFile> captor = ArgumentCaptor.forClass(ResourceFile.class);
        Mockito.verify(apiProvider).setThumbnailToAPI(ArgumentMatchers.eq(API_UUID), captor.capture(),
                ArgumentMatchers.eq(TENANT_DOMAIN));
        List<ResourceFile> captured = captor.getAllValues();
        Assert.assertEquals(1, captured.size());
        Assert.assertEquals(expectedMediaType, captured.get(0).getContentType());
    }

    private void assertSkipped(String fileName, byte[] content) throws Exception {

        writeImage(fileName, content);

        addThumbnailImage(apiWrapper());

        Mockito.verifyZeroInteractions(apiProvider);
    }

    private void addThumbnailImage(ApiTypeWrapper apiTypeWrapper) throws Exception {

        Whitebox.invokeMethod(ImportUtils.class, "addThumbnailImage", archiveDirectory.getAbsolutePath(),
                apiTypeWrapper, apiProvider);
    }

    private ApiTypeWrapper apiWrapper() {

        API api = new API(new APIIdentifier("admin", "PizzaAPI", "1.0.0"));
        api.setUuid(API_UUID);
        return new ApiTypeWrapper(api);
    }

    private File imageFolder() {

        return new File(archiveDirectory, ImportExportConstants.IMAGE_FILE_LOCATION);
    }

    private void writeImage(String fileName, byte[] content) throws IOException {

        FileUtils.writeByteArrayToFile(new File(imageFolder(), fileName), content);
    }
}
