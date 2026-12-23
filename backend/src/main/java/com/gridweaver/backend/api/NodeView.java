package com.gridweaver.backend.api;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record NodeView(String deviceId,String deviceType,String regionId,Double latitude,Double longitude,String connectionStatus,String batteryState) {

}
