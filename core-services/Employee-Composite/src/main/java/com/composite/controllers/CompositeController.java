package com.composite.controllers;

import com.composite.clients.EmployeeDetailsServiceClient;
import com.composite.clients.RatingServiceClient;
import com.composite.clients.SalaryServiceClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CompositeController {

	private static final Logger LOG = LoggerFactory.getLogger(CompositeController.class);

	private final SalaryServiceClient salaryServiceClient;
	private final EmployeeDetailsServiceClient employeeDetailsServiceClient;
	private final RatingServiceClient ratingServiceClient;

	public CompositeController(
			SalaryServiceClient salaryServiceClient,
			EmployeeDetailsServiceClient employeeDetailsServiceClient,
			RatingServiceClient ratingServiceClient) {
		this.salaryServiceClient = salaryServiceClient;
		this.employeeDetailsServiceClient = employeeDetailsServiceClient;
		this.ratingServiceClient = ratingServiceClient;
	}

	@GetMapping(value = "/composite/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
	public String getMashup(@PathVariable("id") int id) {
		LOG.info("Aggregating composite payload for employee id {}", id);

		String salBody = salaryServiceClient.getSalary(id);
		LOG.info("Salary service payload: {}", salBody);

		String empBody = employeeDetailsServiceClient.getEmployee(id);
		LOG.info("Employee details payload: {}", empBody);

		String ratBody = ratingServiceClient.getRating(id);
		LOG.info("Rating service payload: {}", ratBody);

		return "[" + salBody + "," + empBody + "," + ratBody + "]";
	}

	@GetMapping("/zipkin-test")
	public String zipkinCall() {
		String salaryZipkin = salaryServiceClient.callZipkin();
		LOG.info("Downstream salary zipkin response: {}", salaryZipkin);

		String ratingZipkin = ratingServiceClient.callZipkin();
		LOG.info("Downstream rating zipkin response: {}", ratingZipkin);

		LOG.info("Successfull...Check Zipkin for Details");
		return "Successfull...Check Zipkin for Details";
	}
}
