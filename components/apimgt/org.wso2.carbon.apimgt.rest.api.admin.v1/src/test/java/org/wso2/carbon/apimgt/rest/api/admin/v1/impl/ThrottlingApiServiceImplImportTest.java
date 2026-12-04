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
package org.wso2.carbon.apimgt.rest.api.admin.v1.impl;

import org.apache.cxf.jaxrs.ext.multipart.Attachment;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;
import org.wso2.carbon.apimgt.impl.importexport.APIImportExportException;
import org.wso2.carbon.apimgt.rest.api.admin.v1.dto.ExportThrottlePolicyDTO;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import javax.activation.DataHandler;

/**
 * Tests for reading an uploaded throttling policy file during a throttling policy import.
 */
public class ThrottlingApiServiceImplImportTest {

    private static final String JAVA_IO_TMPDIR = "java.io.tmpdir";
    private static final String POLICY_JSON = "{\"type\":\"throttling policy\",\"subtype\":\"subscription\","
            + "\"version\":\"v4.7.0\",\"data\":{}}";
    private static final String POLICY_YAML = "type: throttling policy\nsubtype: subscription\nversion: v4.7.0\n";

    private String originalTmpDir;
    private File tmpDir;

    @Before
    public void setUp() throws Exception {

        // Use an isolated temp location so the test can check that nothing is left behind
        originalTmpDir = System.getProperty(JAVA_IO_TMPDIR);
        tmpDir = new File(originalTmpDir, "throttling-import-" + UUID.randomUUID());
        Assert.assertTrue(tmpDir.mkdirs());
        System.setProperty(JAVA_IO_TMPDIR, tmpDir.getAbsolutePath());
    }

    @After
    public void tearDown() {

        System.setProperty(JAVA_IO_TMPDIR, originalTmpDir);
        org.apache.commons.io.FileUtils.deleteQuietly(tmpDir);
    }

    @Test
    public void testJsonPolicyIsRead() throws Exception {

        ExportThrottlePolicyDTO policy = ThrottlingApiServiceImpl.getImportedPolicy(stream(POLICY_JSON),
                attachment("policy.json"));

        Assert.assertNotNull(policy);
        Assert.assertEquals("subscription", policy.getSubtype());
        assertTempDirectoryRemoved();
    }

    @Test
    public void testYamlPolicyIsRead() throws Exception {

        ExportThrottlePolicyDTO policy = ThrottlingApiServiceImpl.getImportedPolicy(stream(POLICY_YAML),
                attachment("policy.yaml"));

        Assert.assertNotNull(policy);
        Assert.assertEquals("subscription", policy.getSubtype());
        assertTempDirectoryRemoved();
    }

    @Test
    public void testYmlPolicyIsRead() throws Exception {

        ExportThrottlePolicyDTO policy = ThrottlingApiServiceImpl.getImportedPolicy(stream(POLICY_YAML),
                attachment("POLICY.YML"));

        Assert.assertNotNull(policy);
        assertTempDirectoryRemoved();
    }

    @Test
    public void testMissingAttachmentIsRejected() throws Exception {

        assertRejected(null, "File name cannot be null or empty");
    }

    @Test
    public void testEmptyFileNameIsRejected() throws Exception {

        assertRejected(attachment(""), "File name cannot be null or empty");
    }

    @Test
    public void testUnsupportedFileTypeIsRejected() throws Exception {

        assertRejected(attachment("policy.xml"), "Only YAML and JSON files are allowed");
    }

    @Test
    public void testFileNameOutsideImportDirectoryIsRejected() throws Exception {

        assertRejected(attachment(".." + File.separator + "policy.json"), "Invalid file name.");
        Assert.assertFalse(new File(tmpDir, "policy.json").exists());
    }

    private void assertRejected(Attachment fileDetail, String expectedMessage) throws Exception {

        try {
            ThrottlingApiServiceImpl.getImportedPolicy(stream(POLICY_JSON), fileDetail);
            Assert.fail("The uploaded file should have been rejected");
        } catch (APIImportExportException e) {
            Assert.assertTrue(e.getMessage(), e.getMessage().contains(expectedMessage));
        }
        assertTempDirectoryRemoved();
    }

    private void assertTempDirectoryRemoved() {

        String[] remaining = tmpDir.list();
        Set<String> leftOver = remaining == null ? new HashSet<>() : new HashSet<>(Arrays.asList(remaining));
        Assert.assertTrue("Temporary import directory was not removed: " + leftOver, leftOver.isEmpty());
    }

    private static InputStream stream(String content) {

        return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
    }

    private static Attachment attachment(String fileName) {

        DataHandler dataHandler = Mockito.mock(DataHandler.class);
        Mockito.when(dataHandler.getName()).thenReturn(fileName);
        Attachment attachment = Mockito.mock(Attachment.class);
        Mockito.when(attachment.getDataHandler()).thenReturn(dataHandler);
        return attachment;
    }
}
