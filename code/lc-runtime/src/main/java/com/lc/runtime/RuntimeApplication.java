package com.lc.runtime;

import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** 运行时服务：按元数据驱动业务表的动态读写（9104）。 */
@SpringBootApplication
@MapperScan(basePackages = "com.lc.runtime", annotationClass = Mapper.class)
public class RuntimeApplication {

    public static void main(String[] args) {
        SpringApplication.run(RuntimeApplication.class, args);
    }
}