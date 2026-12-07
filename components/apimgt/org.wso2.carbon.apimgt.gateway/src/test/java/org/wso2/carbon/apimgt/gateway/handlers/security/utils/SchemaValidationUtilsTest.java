/*
 * Copyright (c) 2026, WSO2 LLC. (http://www.wso2.com) All Rights Reserved.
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

package org.wso2.carbon.apimgt.gateway.handlers.security.utils;

import org.junit.Assert;
import org.junit.Test;

import java.io.UnsupportedEncodingException;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class SchemaValidationUtilsTest {

    private static final String RESOURCE = "/menu";

    @Test
    public void testNoQueryString() throws UnsupportedEncodingException {
        Assert.assertTrue(SchemaValidationUtils.getQueryParams(RESOURCE, RESOURCE).isEmpty());
    }

    @Test
    public void testEmptyQueryString() throws UnsupportedEncodingException {
        Assert.assertTrue(getQueryParams("/menu?").isEmpty());
    }

    @Test
    public void testAmpersandOnlyQueryString() throws UnsupportedEncodingException {
        Assert.assertTrue(getQueryParams("/menu?&").isEmpty());
    }

    @Test
    public void testQuestionMarkAsQueryParamName() throws UnsupportedEncodingException {
        Assert.assertEquals(params("?", ""), getQueryParams("/menu??"));
    }

    @Test
    public void testQueryParamWithoutValue() throws UnsupportedEncodingException {
        Assert.assertEquals(params("flag", ""), getQueryParams("/menu?flag"));
    }

    @Test
    public void testQueryParamWithEmptyValue() throws UnsupportedEncodingException {
        Assert.assertEquals(params("flag", ""), getQueryParams("/menu?flag="));
    }

    @Test
    public void testEmptySegmentsAreIgnored() throws UnsupportedEncodingException {
        Assert.assertEquals(params("a", "1", "b", "2"), getQueryParams("/menu?a=1&&b=2"));
        Assert.assertEquals(params("a", "1"), getQueryParams("/menu?&a=1&"));
    }

    @Test
    public void testQuestionMarkInsideQueryString() throws UnsupportedEncodingException {
        Assert.assertEquals(params("a", "1?b=2"), getQueryParams("/menu?a=1?b=2"));
    }

    @Test
    public void testEqualsSignInsideValue() throws UnsupportedEncodingException {
        Assert.assertEquals(params("a", "b=c"), getQueryParams("/menu?a=b=c"));
    }

    @Test
    public void testEmptyName() throws UnsupportedEncodingException {
        Assert.assertEquals(params("", "v"), getQueryParams("/menu?=v"));
    }

    @Test
    public void testDecodedNameAndValue() throws UnsupportedEncodingException {
        Assert.assertEquals(params("a b", "x y+z"), getQueryParams("/menu?a%20b=x+y%2Bz"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void testInvalidPercentEncoding() throws UnsupportedEncodingException {
        getQueryParams("/menu?a=%zz");
    }

    @Test(expected = IllegalArgumentException.class)
    public void testIncompletePercentEncoding() throws UnsupportedEncodingException {
        getQueryParams("/menu?a=%");
    }

    private static Map<String, Collection<String>> getQueryParams(String apiResource)
            throws UnsupportedEncodingException {
        return SchemaValidationUtils.getQueryParams(apiResource, RESOURCE);
    }

    private static Map<String, Collection<String>> params(String... nameValuePairs) {
        Map<String, Collection<String>> params = new HashMap<>();
        for (int i = 0; i < nameValuePairs.length; i += 2) {
            params.put(nameValuePairs[i], Collections.singleton(nameValuePairs[i + 1]));
        }
        return params;
    }
}
