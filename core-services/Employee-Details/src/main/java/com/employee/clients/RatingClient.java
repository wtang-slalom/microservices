package com.employee.clients;

import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange
public interface RatingClient {

    @GetExchange("/ratings/zipkin")
    String callZipkin();
}
