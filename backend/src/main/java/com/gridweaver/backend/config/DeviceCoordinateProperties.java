package com.gridweaver.backend.config;

import java.util.HashMap;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "gridweaver")
public class DeviceCoordinateProperties {

	private Map<String, Coordinates> devices = new HashMap<>();

	public Map<String, Coordinates> getDevices() {
		return devices;
	}

	public void setDevices(Map<String, Coordinates> devices) {
		this.devices = devices;
	}

	public static class Coordinates {

		private Double latitude;
		private Double longitude;

		public Double getLatitude() {
			return latitude;
		}

		public void setLatitude(Double latitude) {
			this.latitude = latitude;
		}

		public Double getLongitude() {
			return longitude;
		}

		public void setLongitude(Double longitude) {
			this.longitude = longitude;
		}
	}

}
