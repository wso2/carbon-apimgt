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
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.wso2.carbon.apimgt.gateway.handlers.security.utils;

import org.junit.Assert;
import org.junit.Test;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;

/**
 * Unit tests for {@link SchemaValidationUtils#getQueryParams(String, String)}.
 */
public class SchemaValidationUtilsTest {

    private static final String PATH = "/menu";

    @Test
    public void testGetQueryParamsWithoutQueryString() throws Exception {

        Map<String, Collection<String>> queryParams = SchemaValidationUtils.getQueryParams(PATH, PATH);
        Assert.assertTrue(queryParams.isEmpty());
    }

    @Test
    public void testGetQueryParamsWithEmptyQueryString() throws Exception {

        Map<String, Collection<String>> queryParams = SchemaValidationUtils.getQueryParams("/menu?", PATH);
        Assert.assertTrue(queryParams.isEmpty());
    }

    @Test
    public void testGetQueryParamsWithDoubleQuestionMark() throws Exception {

        // Only the first '?' starts the query string, so the second '?' is treated as a key with an empty value.
        Map<String, Collection<String>> queryParams = SchemaValidationUtils.getQueryParams("/menu??", PATH);
        Assert.assertEquals(1, queryParams.size());
        Assert.assertEquals(Collections.singleton(""), queryParams.get("?"));
    }

    @Test
    public void testGetQueryParamsWithOnlyAmpersand() throws Exception {

        Map<String, Collection<String>> queryParams = SchemaValidationUtils.getQueryParams("/menu?&", PATH);
        Assert.assertTrue(queryParams.isEmpty());
    }

    @Test
    public void testGetQueryParamsWithValues() throws Exception {

        Map<String, Collection<String>> queryParams =
                SchemaValidationUtils.getQueryParams("/menu?type=veg&limit=10", PATH);
        Assert.assertEquals(2, queryParams.size());
        Assert.assertEquals(Collections.singleton("veg"), queryParams.get("type"));
        Assert.assertEquals(Collections.singleton("10"), queryParams.get("limit"));
    }

    @Test
    public void testGetQueryParamsWithoutEqualsSign() throws Exception {

        Map<String, Collection<String>> queryParams = SchemaValidationUtils.getQueryParams("/menu?flag", PATH);
        Assert.assertEquals(Collections.singleton(""), queryParams.get("flag"));
    }

    @Test
    public void testGetQueryParamsWithEmptySegments() throws Exception {

        Map<String, Collection<String>> queryParams =
                SchemaValidationUtils.getQueryParams("/menu?type=veg&&limit=10&", PATH);
        Assert.assertEquals(2, queryParams.size());
        Assert.assertEquals(Collections.singleton("veg"), queryParams.get("type"));
        Assert.assertEquals(Collections.singleton("10"), queryParams.get("limit"));
    }

    @Test
    public void testGetQueryParamsWithQuestionMarkInValue() throws Exception {

        Map<String, Collection<String>> queryParams =
                SchemaValidationUtils.getQueryParams("/menu?redirect=a?b", PATH);
        Assert.assertEquals(Collections.singleton("a?b"), queryParams.get("redirect"));
    }

    @Test
    public void testGetQueryParamsDecodesValues() throws Exception {

        Map<String, Collection<String>> queryParams =
                SchemaValidationUtils.getQueryParams("/menu?name=hello%20world", PATH);
        Assert.assertEquals(Collections.singleton("hello world"), queryParams.get("name"));
    }
}
