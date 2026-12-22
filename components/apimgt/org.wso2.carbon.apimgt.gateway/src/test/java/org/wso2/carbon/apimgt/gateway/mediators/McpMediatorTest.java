/*
 * Copyright (c) 2026, Choreo Labs LLC. (https://choreolabs.com).
 *
 * Choreo Labs licenses this file to you under the Apache License,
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

package org.wso2.carbon.apimgt.gateway.mediators;

import org.apache.synapse.MessageContext;
import org.apache.synapse.mediators.base.SequenceMediator;
import org.apache.synapse.transport.util.MessageHandler;
import org.apache.synapse.transport.util.MessageHandlerProvider;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;
import org.wso2.carbon.apimgt.gateway.exception.McpException;
import org.wso2.carbon.apimgt.gateway.TestUtils;

/**
 * Unit tests for {@link McpMediator#isContentAware()}.
 *
 * <p>The OUT flow must not be content aware: otherwise Synapse builds the backend response before the mediator
 * runs, which fails for response bodies compressed with an encoding Synapse cannot decompress (br, zstd) and
 * holds back streamed (SSE) responses until the backend finishes.</p>
 */
@RunWith(PowerMockRunner.class)
@PrepareForTest({MessageHandlerProvider.class})
public class McpMediatorTest {

    private McpMediator mediatorWithDirection(String direction) {
        McpMediator mediator = new McpMediator();
        mediator.setMcpDirection(direction);
        return mediator;
    }

    @Test
    public void testOutFlowIsNotContentAware() {
        Assert.assertFalse(mediatorWithDirection("OUT").isContentAware());
    }

    @Test
    public void testInFlowIsContentAware() {
        Assert.assertTrue(mediatorWithDirection("IN").isContentAware());
    }

    @Test
    public void testUnsetDirectionIsContentAware() {
        Assert.assertTrue(new McpMediator().isContentAware());
    }

    /**
     * Runs a sequence holding one McpMediator of the given direction and returns whether Synapse asked a message
     * handler to build the message before invoking it.
     */
    private boolean synapseBuiltMessage(String direction) throws Exception {
        MessageHandler handler = Mockito.mock(MessageHandler.class);
        PowerMockito.mockStatic(MessageHandlerProvider.class);
        PowerMockito.when(MessageHandlerProvider.getMessageHandler(Mockito.any(
                org.apache.axis2.context.MessageContext.class))).thenReturn(handler);

        McpMediator mediator = new McpMediator() {
            @Override
            public boolean mediate(MessageContext messageContext) {
                return true;
            }
        };
        mediator.setMcpDirection(direction);
        SequenceMediator sequence = new SequenceMediator();
        sequence.addChild(mediator);
        MessageContext messageContext = TestUtils.getMessageContext("/echo-mcp", "1.0.0");
        // Synapse derives the sequence's content awareness from its children during init
        sequence.init(messageContext.getEnvironment());
        sequence.mediate(messageContext);

        try {
            Mockito.verify(handler, Mockito.atLeastOnce()).buildMessage(
                    Mockito.any(org.apache.axis2.context.MessageContext.class), Mockito.anyBoolean());
            return true;
        } catch (AssertionError e) {
            return false;
        }
    }

    /**
     * Synapse builds the message before running a content aware child. The OUT flow must therefore leave the
     * message unbuilt, while the IN flow (which reads the JSON-RPC request) still gets it built.
     */
    @Test
    public void testSynapseDoesNotBuildMessageForOutFlow() throws Exception {
        Assert.assertFalse(synapseBuiltMessage("OUT"));
    }

    @Test
    public void testSynapseBuildsMessageForInFlow() throws Exception {
        Assert.assertTrue(synapseBuiltMessage("IN"));
    }
    /** A text detail (such as the unsupported content type message) reaches the client. */
    @Test
    public void testFailureDetailUsesTextData() {
        McpException e = new McpException(-32600, "Invalid Request", "Unsupported content type, Found: text/plain");
        Assert.assertEquals("Unsupported content type, Found: text/plain", McpMediator.getFailureDetail(e));
    }

    /** Wrapped exceptions stay in the log: the client gets the plain error message. */
    @Test
    public void testFailureDetailHidesNonTextData() {
        McpException e = new McpException(-32603, "Internal error", new java.io.IOException("secret path /x/y"));
        Assert.assertEquals("Internal error", McpMediator.getFailureDetail(e));
    }

    @Test
    public void testFailureDetailWithoutData() {
        Assert.assertEquals("Invalid Request",
                McpMediator.getFailureDetail(new McpException(-32600, "Invalid Request", null)));
    }
}
