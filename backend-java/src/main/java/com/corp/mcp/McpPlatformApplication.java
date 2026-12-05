package com.corp.mcp;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.corp.mcp.mapper")
public class McpPlatformApplication {
    public static void main(String[] args) {
        SpringApplication.run(McpPlatformApplication.class, args);
    }
}
