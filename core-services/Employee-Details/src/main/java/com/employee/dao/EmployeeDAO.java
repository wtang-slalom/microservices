package com.employee.dao;

import java.util.ArrayList;
import java.util.List;

import com.employee.model.Employee;
import org.springframework.stereotype.Component;

@Component
public class EmployeeDAO {

	private static final List<Employee> employees = new ArrayList<>();

	static {
		employees.add(new Employee(1, "Siddharth", "Hyderabad", "Telugu"));
		employees.add(new Employee(2, "Ranjay", "Bangalore", "Hindi"));
		employees.add(new Employee(3, "Thomas", "Kerala", "Malayalam"));
	}

	public List<Employee> list() {
		return employees;
	}

	public Employee get(int id) {
		for (Employee c : employees) {
			if (c.getId() == id) {
				return c;
			}
		}
		return null;
	}
}
