package com.composite.clients;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange(accept = MediaType.APPLICATION_JSON_VALUE)
public interface EmployeeDetailsServiceClient {

	@GetExchange("/employees/{id}")
	String getEmployee(@PathVariable("id") int id);
}
