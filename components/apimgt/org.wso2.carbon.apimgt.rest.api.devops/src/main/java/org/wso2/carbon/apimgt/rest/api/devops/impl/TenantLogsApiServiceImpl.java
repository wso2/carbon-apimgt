/*
 *
 *   Copyright (c) 2022, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
 *
 *   WSO2 Inc. licenses this file to you under the Apache License,
 *   Version 2.0 (the "License"); you may not use this file except
 *   in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing,
 *  software distributed under the License is distributed on an
 *  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 *  KIND, either express or implied.  See the License for the
 *  specific language governing permissions and limitations
 *  under the License.
 *
 */
package org.wso2.carbon.apimgt.rest.api.devops.impl;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.cxf.jaxrs.ext.MessageContext;
import org.json.simple.JSONObject;
import org.wso2.carbon.apimgt.api.APIManagementException;
import org.wso2.carbon.apimgt.api.ExceptionCodes;
import org.wso2.carbon.apimgt.api.model.APIInfo;
import org.wso2.carbon.apimgt.devops.impl.logging.APILoggingImpl;
import org.wso2.carbon.apimgt.impl.APIConstants;
import org.wso2.carbon.apimgt.impl.dao.ApiMgtDAO;
import org.wso2.carbon.apimgt.impl.dto.APILogInfoDTO;
import org.wso2.carbon.apimgt.impl.utils.APIUtil;
import org.wso2.carbon.apimgt.rest.api.common.RestApiCommonUtil;
import org.wso2.carbon.apimgt.rest.api.devops.DevopsAPIUtils;
import org.wso2.carbon.apimgt.rest.api.devops.TenantLogsApiService;
import org.wso2.carbon.apimgt.rest.api.devops.dto.LoggingApiInputDTO;
import org.wso2.carbon.apimgt.rest.api.devops.dto.LoggingApiOutputListDTO;

import java.util.List;
import javax.ws.rs.core.Response;

/**
 * Devops API implementation.
 */
public class TenantLogsApiServiceImpl implements TenantLogsApiService {

    private static final Log log = LogFactory.getLog(TenantLogsApiServiceImpl.class);

    public Response tenantLogsTenantApisApiIdGet(String tenant, String apiId, MessageContext messageContext)
            throws APIManagementException {
        APILoggingImpl apiLoggingImpl = new APILoggingImpl();
        List<APILogInfoDTO> apiLogInfoDTOList = apiLoggingImpl.getAPILoggerListByApiId(tenant, apiId);
        LoggingApiOutputListDTO loggingApiOutputListDT = DevopsAPIUtils.getLoggingAPIList(apiLogInfoDTOList);
        return Response.ok().entity(loggingApiOutputListDT).build();
    }

    public Response tenantLogsTenantApisApiIdPut(String tenant, String apiId, LoggingApiInputDTO loggingApiInputDTO,
            MessageContext messageContext) throws APIManagementException {
        if (apiId != null) {
            if (DevopsAPIUtils.validateLogLevel(loggingApiInputDTO.getLogLevel())) {
                APILoggingImpl apiLoggingImpl = new APILoggingImpl();
                String logLevel = loggingApiInputDTO.getLogLevel().toUpperCase();
                apiLoggingImpl.addUpdateAPILogger(tenant, apiId, logLevel,
                        loggingApiInputDTO.getResourceMethod(),loggingApiInputDTO.getResourcePath());
                logAPILogLevelChange(tenant, apiId, logLevel, loggingApiInputDTO.getResourceMethod(),
                        loggingApiInputDTO.getResourcePath());
                return Response.ok().entity(loggingApiInputDTO).build();
            } else {
                throw new APIManagementException("The input log level is incorrect: Input log level : " +
                        loggingApiInputDTO.getLogLevel(),
                        ExceptionCodes.from(ExceptionCodes.LOGGING_API_INCORRECT_LOG_LEVEL));
            }
        } else {
            throw new APIManagementException("API ID is missing",
                    ExceptionCodes.from(ExceptionCodes.LOGGING_API_MISSING_DATA));
        }
    }

    public Response tenantLogsTenantApisGet(String tenant, String logLevel, MessageContext messageContext)
            throws APIManagementException {
        APILoggingImpl apiLoggingImpl = new APILoggingImpl();
        List<APILogInfoDTO> apiLogInfoDTOList = apiLoggingImpl.getAPILoggerList(tenant, logLevel);
        LoggingApiOutputListDTO loggingApiOutputListDTO = DevopsAPIUtils.getLoggingAPIList(apiLogInfoDTOList);
        return Response.ok().entity(loggingApiOutputListDTO).build();
    }

    /**
     * Writes an audit log entry for a successful per-API (or per-resource) log level change.
     * The log level is already updated at this point, so a failure here must not fail the request.
     */
    private void logAPILogLevelChange(String tenant, String apiId, String logLevel, String resourceMethod,
                                      String resourcePath) {
        JSONObject logObject = new JSONObject();
        logObject.put(APIConstants.AuditLogConstants.API_ID, apiId);
        try {
            APIInfo apiInfo = ApiMgtDAO.getInstance().getAPIInfoByUUID(apiId);
            if (apiInfo != null) {
                logObject.put(APIConstants.AuditLogConstants.NAME, apiInfo.getName());
                logObject.put(APIConstants.AuditLogConstants.VERSION, apiInfo.getVersion());
                logObject.put(APIConstants.AuditLogConstants.CONTEXT, apiInfo.getContext());
            }
        } catch (APIManagementException e) {
            log.warn("Error while retrieving API details for the log level change audit log of API: " + apiId, e);
        }
        logObject.put(APIConstants.AuditLogConstants.API_ORGANIZATION, tenant);
        logObject.put(APIConstants.AuditLogConstants.API_LOG_LEVEL, logLevel);
        if (resourceMethod != null && resourcePath != null) {
            logObject.put(APIConstants.AuditLogConstants.API_RESOURCE_METHOD, resourceMethod.toUpperCase());
            logObject.put(APIConstants.AuditLogConstants.API_RESOURCE_PATH, resourcePath);
        }
        APIUtil.logAuditMessage(APIConstants.AuditLogConstants.API, logObject.toString(),
                APIConstants.AuditLogConstants.LOG_LEVEL_CHANGED, RestApiCommonUtil.getLoggedInUsername());
    }
}
