package com.bankingsystem.banksystem;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for the Bank System application.
 *
 * @SpringBootApplication is a convenience annotation combining three annotations:
 *
 *  1. @Configuration     - Marks this class as a source of Spring bean definitions.
 *
 *  2. @EnableAutoConfiguration - Tells Spring Boot to auto-configure itself based on
 *                                JARs found on the classpath. Because we have
 *                                spring-boot-starter-web, Tomcat and Spring MVC are
 *                                configured automatically with zero XML.
 *
 *  3. @ComponentScan - Scans this package (and sub-packages) for classes annotated
 *                      with @Component, @RestController, @Service, etc., and
 *                      registers them as Spring-managed beans.
 *
 * SpringApplication.run() starts the embedded Tomcat server, wires all beans,
 * and makes the application ready to accept HTTP requests.
 */
@SpringBootApplication
public class BankSystemApplication {

    public static void main(String[] args) {
        SpringApplication.run(BankSystemApplication.class, args);
    }
}