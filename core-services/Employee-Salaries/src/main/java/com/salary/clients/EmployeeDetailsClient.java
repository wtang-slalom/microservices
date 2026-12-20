package com.salary.clients;

import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange
public interface EmployeeDetailsClient {

    @GetExchange("/employees/zipkin")
    String callZipkin();
}
