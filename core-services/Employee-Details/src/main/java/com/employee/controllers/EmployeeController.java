package com.employee.controllers;

import java.util.List;

import com.employee.clients.RatingClient;
import com.employee.dao.EmployeeDAO;
import com.employee.model.Employee;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EmployeeController {

	private static final Logger LOG = LoggerFactory.getLogger(EmployeeController.class);

	private final EmployeeDAO employeeDAO;
	private final RatingClient ratingClient;

	public EmployeeController(EmployeeDAO employeeDAO, RatingClient ratingClient) {
		this.employeeDAO = employeeDAO;
		this.ratingClient = ratingClient;
	}

	@GetMapping("/employees")
	public List<Employee> getEmployees() {
		LOG.info("Inside get employees");
		return employeeDAO.list();
	}

	@RequestMapping("/employees/{id}")
	@CircuitBreaker(name = "getEmployeeById", fallbackMethod = "dummyRecord")
	public ResponseEntity<?> getEmployee(@PathVariable("id") int id) {
		Employee employee = employeeDAO.get(id);
		LOG.info("Employee ID is {}", id);
		if (employee == null) {
			LOG.warn("No Employee found for ID {}", id);
			throw new RuntimeException("No Employee found for ID " + id);
		}
		return new ResponseEntity<>(employee, HttpStatus.OK);
	}

	public ResponseEntity<?> dummyRecord(int id, Throwable ex) {
		Employee employee = employeeDAO.get(id);
		if (employee == null) {
			LOG.warn("Inside Fallback Method for Employee ID {}: {}", id, ex.toString());
			return ResponseEntity.ok()
					.contentType(MediaType.APPLICATION_JSON)
					.body("{\"id\":" + id + ", \"name\":\"Fallback Name\"}");
		}
		return new ResponseEntity<>(employee, HttpStatus.OK);
	}

	@RequestMapping("/employees/zipkin")
	public String zipkinCall() {
		String downstream = ratingClient.callZipkin();
		LOG.info("Downstream rating zipkin response: {}", downstream);
		LOG.info("Successfull...Check Zipkin for Details");
		return "Successfull...Check Zipkin for Details";
	}

	@RestController
	@RefreshScope
	public static class ConfigExample {

		@Value("${name:Siddharth}")
		private String name;

		@Value("${id:67}")
		private String id;

		@Value("${city:New York}")
		private String city;

		@Value("${language:Java}")
		private String language;

		@GetMapping(value = "/employees/67", produces = MediaType.APPLICATION_JSON_VALUE)
		public String sayValue() {
			return "{\"id\":\"" + id + "\", \"name\":\"" + name + "\", \"city\":\"" + city + "\", \"language\":\"" + language + "\"}";
		}
	}
}
