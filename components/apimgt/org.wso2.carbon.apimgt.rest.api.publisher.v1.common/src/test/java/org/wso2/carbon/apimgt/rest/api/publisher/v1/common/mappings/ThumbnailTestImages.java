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

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * Creates encoded test images. Kept apart from the PowerMock based tests, which list it in their PowerMockIgnore,
 * so that image encoding runs in the normal class loader without PowerMock instrumentation.
 */
public final class ThumbnailTestImages {

    private ThumbnailTestImages() {

    }

    /**
     * Creates an image of the given size encoded in the given format.
     *
     * @param format Image format name, such as png
     * @param width  Image width
     * @param height Image height
     * @return Encoded image
     */
    public static byte[] image(String format, int width, int height) {

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, 0xFF0000);
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        try {
            if (!ImageIO.write(image, format, outputStream)) {
                throw new IllegalStateException("No image writer for " + format);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not create a " + format + " test image", e);
        }
        return outputStream.toByteArray();
    }
}
