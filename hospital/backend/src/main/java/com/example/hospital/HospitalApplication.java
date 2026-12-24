package com.example.hospital;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 说明：不使用 @MapperScan，改由 mybatis-spring-boot-starter 自动扫描带 @Mapper 的接口，
 * 避免把 common 包里的普通接口误注册成 Mapper。
 */
@SpringBootApplication
public class HospitalApplication {

    /**
     * 把命令行参数交给 SpringApplication.run，创建容器并启动内嵌 Web 服务。
     * 建表和初始数据导入由独立 SQL 脚本完成。
     */
    public static void main(String[] args) {
        SpringApplication.run(HospitalApplication.class, args);
    }
}
