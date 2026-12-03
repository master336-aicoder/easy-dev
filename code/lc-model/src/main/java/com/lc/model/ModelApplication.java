package com.lc.model;

import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** 建模服务：应用、模块、实体、字段等元数据的维护入口。 */
@SpringBootApplication
@MapperScan(basePackages = "com.lc.model", annotationClass = Mapper.class)
public class ModelApplication {

    public static void main(String[] args) {
        SpringApplication.run(ModelApplication.class, args);
    }
}
