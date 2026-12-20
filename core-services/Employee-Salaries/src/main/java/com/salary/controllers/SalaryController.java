package com.salary.controllers;

import java.util.List;

import com.salary.clients.EmployeeDetailsClient;
import com.salary.dao.SalaryDAO;
import com.salary.model.Salary;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SalaryController {

	private static final Logger LOG = LoggerFactory.getLogger(SalaryController.class);

	private final SalaryDAO salaryDAO;
	private final EmployeeDetailsClient employeeDetailsClient;

	public SalaryController(SalaryDAO salaryDAO, EmployeeDetailsClient employeeDetailsClient) {
		this.salaryDAO = salaryDAO;
		this.employeeDetailsClient = employeeDetailsClient;
	}

	@GetMapping("/salaries")
	public List<Salary> getSalaries() {
		LOG.info("Inside get Salaries");
		return salaryDAO.list();
	}

	@RequestMapping("/salary/{id}")
	@CircuitBreaker(name = "getSalaryById", fallbackMethod = "dummyRecord")
	public ResponseEntity<?> getSalary(@PathVariable("id") int id) {
		LOG.info("Salary ID is {}", id);
		Salary salary = salaryDAO.get(id);
		if (salary == null) {
			LOG.warn("No Salary found for ID {}", id);
			throw new RuntimeException("No Salary found for ID " + id);
		}
		return new ResponseEntity<>(salary, HttpStatus.OK);
	}

	public ResponseEntity<?> dummyRecord(int id, Throwable ex) {
		Salary salary = salaryDAO.get(id);
		if (salary == null) {
			LOG.warn("Inside Fallback Method for Salary ID {}: {}", id, ex.toString());
			return ResponseEntity.ok()
					.contentType(MediaType.APPLICATION_JSON)
					.body("{\"id\":" + id + ", \"salary\":\"Fallback Salary\"}");
		}
		return new ResponseEntity<>(salary, HttpStatus.OK);
	}

	@RequestMapping("/salary/zipkin")
	public String zipkinCall() {
		String downstream = employeeDetailsClient.callZipkin();
		LOG.info("Downstream employee-details zipkin response: {}", downstream);
		LOG.info("Successfull...Check Zipkin for Details");
		return "Successfull...Check Zipkin for Details";
	}
}
