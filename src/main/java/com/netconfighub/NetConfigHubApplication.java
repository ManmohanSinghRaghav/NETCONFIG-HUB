package com.netconfighub;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;

@SpringBootApplication
@EnableSpringDataWebSupport(pageSerializationMode =
        EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO)
@OpenAPIDefinition(info = @Info(
        title = "NetConfig Hub API",
        version = "v1",
        description = "Network device and versioned configuration management"))
public class NetConfigHubApplication {

    public static void main(String[] args) {
        SpringApplication.run(NetConfigHubApplication.class, args);
    }
}
