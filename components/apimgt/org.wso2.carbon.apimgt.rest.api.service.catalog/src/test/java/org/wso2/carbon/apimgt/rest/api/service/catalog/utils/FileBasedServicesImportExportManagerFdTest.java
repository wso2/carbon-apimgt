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

package org.wso2.carbon.apimgt.rest.api.service.catalog.utils;

import org.junit.Assert;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Importing a service archive writes the uploaded stream to a file and extracts it. The file handle
 * it opens has to be closed, otherwise every import leaves one open until the process runs out.
 */
public class FileBasedServicesImportExportManagerFdTest {

    private static final int IMPORTS = 200;
    private static final int ALLOWED_GROWTH = 20;

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void importingAServiceDoesNotLeakFileDescriptors() throws Exception {
        Path fdDir = new File("/proc/self/fd").toPath();
        Assume.assumeTrue("/proc/self/fd is available on Linux only", Files.isDirectory(fdDir));

        byte[] archive = zipOf("metadata.yaml", "name: TestSvc\nversion: 1.0.0\n");
        int before = countOpenDescriptors(fdDir);
        for (int i = 0; i < IMPORTS; i++) {
            File target = tempFolder.newFolder("import-" + i);
            new FileBasedServicesImportExportManager(target.getPath())
                    .importService(new ByteArrayInputStream(archive));
        }
        int after = countOpenDescriptors(fdDir);
        Assert.assertTrue("open descriptors grew by " + (after - before) + " over " + IMPORTS + " imports",
                after - before < ALLOWED_GROWTH);
    }

    private static int countOpenDescriptors(Path fdDir) throws Exception {
        try (Stream<Path> entries = Files.list(fdDir)) {
            return (int) entries.count();
        }
    }

    private static byte[] zipOf(String name, String content) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry(name));
            zip.write(content.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return bytes.toByteArray();
    }
}
