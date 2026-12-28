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

package org.wso2.carbon.apimgt.rest.api.store.v1.impl;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

import javax.ws.rs.core.StreamingOutput;

/**
 * Tests for streaming a generated client SDK of an API from the developer portal.
 */
public class ApisApiServiceImplSdkTest {

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    private static void writeFile(File file, String content) throws IOException {

        try (OutputStream out = new FileOutputStream(file)) {
            out.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }

    @Test
    public void testSdkIsStreamedAndTemporaryDirectoryIsRemoved() throws Exception {

        File sdkTempDirectory = temporaryFolder.newFolder("sdk-temp");
        File sdkArchive = new File(sdkTempDirectory, "PizzaShack_1.0.0_java.zip");
        writeFile(sdkArchive, "sdk-archive-content");

        StreamingOutput sdkStream = ApisApiServiceImpl.streamAndRemoveSdk(sdkArchive, sdkTempDirectory);

        // the generated SDK is kept until the response body is written
        Assert.assertTrue(sdkTempDirectory.exists());
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        sdkStream.write(body);

        Assert.assertEquals("sdk-archive-content", new String(body.toByteArray(), StandardCharsets.UTF_8));
        Assert.assertFalse(sdkTempDirectory.exists());
    }

    @Test
    public void testTemporaryDirectoryIsRemovedWhenTheArchiveCannotBeRead() throws Exception {

        File sdkTempDirectory = temporaryFolder.newFolder("sdk-temp");
        StreamingOutput sdkStream = ApisApiServiceImpl.streamAndRemoveSdk(new File(sdkTempDirectory, "missing.zip"),
                sdkTempDirectory);

        try {
            sdkStream.write(new ByteArrayOutputStream());
            Assert.fail("Streaming an SDK archive that does not exist should fail");
        } catch (IOException e) {
            // expected
        }
        Assert.assertFalse(sdkTempDirectory.exists());
    }
}
