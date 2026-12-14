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

package org.wso2.carbon.apimgt.gateway.utils;

import org.apache.axiom.om.OMAbstractFactory;
import org.apache.axiom.soap.SOAPFactory;
import org.apache.synapse.MessageContext;
import org.apache.synapse.core.axis2.Axis2MessageContext;
import org.apache.synapse.mediators.AbstractMediator;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;
import org.wso2.carbon.apimgt.gateway.TestUtils;
import org.wso2.carbon.apimgt.gateway.handlers.Utils;
import org.wso2.carbon.apimgt.gateway.mcp.response.McpResponseDto;
import org.wso2.carbon.apimgt.impl.APIConstants;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Unit tests for {@link MCPUtils#handleMCPFailure(MessageContext, McpResponseDto)}.
 *
 * <p>In the response flow the transport headers still hold the backend's response headers. An MCP failure replaces
 * the body with a plain JSON-RPC error, so a stale {@code Content-Encoding} (e.g. br or zstd) must not be sent
 * with it: clients cannot decode the error and report a network failure with no HTTP status.</p>
 */
@RunWith(PowerMockRunner.class)
@PrepareForTest({Utils.class})
public class MCPUtilsFailureTest {

    private static final String CONTENT_ENCODING = "Content-Encoding";

    /** Records the transport headers it sees and stops the failure handling (like a handler that sent the reply). */
    private static class HeaderCapturingSequence extends AbstractMediator {
        private Map<?, ?> seenHeaders;

        @Override
        public boolean mediate(MessageContext messageContext) {
            org.apache.axis2.context.MessageContext axis2 = ((Axis2MessageContext) messageContext)
                    .getAxis2MessageContext();
            Object headers = axis2.getProperty(org.apache.axis2.context.MessageContext.TRANSPORT_HEADERS);
            seenHeaders = headers instanceof Map ? new HashMap<>((Map<?, ?>) headers) : null;
            return false;
        }
    }

    private MessageContext newMessageContext(Map<String, Object> transportHeaders) throws Exception {
        MessageContext messageContext = TestUtils.getMessageContext("/echo-mcp", "1.0.0");
        org.apache.axis2.context.MessageContext axis2 =
                ((Axis2MessageContext) messageContext).getAxis2MessageContext();
        SOAPFactory factory = OMAbstractFactory.getSOAP11Factory();
        axis2.setEnvelope(factory.getDefaultEnvelope());
        if (transportHeaders == null) {
            axis2.removeProperty(org.apache.axis2.context.MessageContext.TRANSPORT_HEADERS);
        } else {
            axis2.setProperty(org.apache.axis2.context.MessageContext.TRANSPORT_HEADERS, transportHeaders);
        }
        return messageContext;
    }

    private static McpResponseDto failure() {
        return new McpResponseDto("tool call failed", APIConstants.MCP.RpcConstants.INTERNAL_ERROR_CODE, null);
    }

    private static Map<?, ?> transportHeadersOf(MessageContext messageContext) {
        return (Map<?, ?>) ((Axis2MessageContext) messageContext).getAxis2MessageContext()
                .getProperty(org.apache.axis2.context.MessageContext.TRANSPORT_HEADERS);
    }

    /** The failure sequence must already see the header gone, so the default sequence cannot re-send it. */
    @Test
    public void testContentEncodingRemovedBeforeFailureSequenceRuns() throws Exception {
        Map<String, Object> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        headers.put(CONTENT_ENCODING, "zstd");
        headers.put("Content-Type", "application/json");
        MessageContext messageContext = newMessageContext(headers);
        HeaderCapturingSequence sequence = new HeaderCapturingSequence();
        messageContext.getConfiguration().addSequence(APIConstants.MCP.MCP_FAILURE_HANDLER,
                wrap(sequence));

        MCPUtils.handleMCPFailure(messageContext, failure());

        Assert.assertNotNull("failure sequence was not executed", sequence.seenHeaders);
        Assert.assertFalse(sequence.seenHeaders.containsKey(CONTENT_ENCODING));
        Assert.assertEquals("other headers must be left alone", "application/json",
                sequence.seenHeaders.get("Content-Type"));
    }

    /** Header names in a plain (case-sensitive) map may arrive in any case. */
    @Test
    public void testContentEncodingRemovedRegardlessOfCase() throws Exception {
        Map<String, Object> headers = new HashMap<>();
        headers.put("content-encoding", "br");
        headers.put("Accept", "application/json");
        MessageContext messageContext = newMessageContext(headers);
        HeaderCapturingSequence sequence = new HeaderCapturingSequence();
        messageContext.getConfiguration().addSequence(APIConstants.MCP.MCP_FAILURE_HANDLER, wrap(sequence));

        MCPUtils.handleMCPFailure(messageContext, failure());

        Assert.assertFalse(sequence.seenHeaders.containsKey("content-encoding"));
        Assert.assertEquals("application/json", sequence.seenHeaders.get("Accept"));
    }

    /** With no failure sequence defined, the Java fallback writes the error and must not carry the header either. */
    @Test
    public void testContentEncodingRemovedOnFallbackPath() throws Exception {
        Map<String, Object> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        headers.put(CONTENT_ENCODING, "gzip");
        MessageContext messageContext = newMessageContext(headers);
        PowerMockito.mockStatic(Utils.class);

        MCPUtils.handleMCPFailure(messageContext, failure());

        Assert.assertFalse(transportHeadersOf(messageContext).containsKey(CONTENT_ENCODING));
        PowerMockito.verifyStatic(Utils.class);
        Utils.sendFault(messageContext, 500);
    }

    /** A failure with no Content-Encoding (or no header map at all) must be handled exactly as before. */
    @Test
    public void testNoContentEncodingAndMissingHeaderMapAreHandled() throws Exception {
        PowerMockito.mockStatic(Utils.class);

        Map<String, Object> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        headers.put("Content-Type", "application/json");
        MessageContext withoutEncoding = newMessageContext(headers);
        MCPUtils.handleMCPFailure(withoutEncoding, failure());
        Assert.assertEquals("application/json", transportHeadersOf(withoutEncoding).get("Content-Type"));

        MessageContext withoutHeaderMap = newMessageContext(null);
        MCPUtils.handleMCPFailure(withoutHeaderMap, failure());

        // Both failures must still complete through the normal fallback and send the error reply
        PowerMockito.verifyStatic(Utils.class, Mockito.times(2));
        Utils.sendFault(Mockito.any(MessageContext.class), Mockito.eq(500));
    }

    private static org.apache.synapse.mediators.base.SequenceMediator wrap(AbstractMediator mediator) {
        org.apache.synapse.mediators.base.SequenceMediator sequence =
                new org.apache.synapse.mediators.base.SequenceMediator();
        sequence.addChild(mediator);
        return sequence;
    }
}
