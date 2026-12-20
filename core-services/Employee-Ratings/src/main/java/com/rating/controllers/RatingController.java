package com.rating.controllers;

import java.util.List;

import com.rating.dao.RatingDAO;
import com.rating.model.Rating;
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
public class RatingController {

	private static final Logger LOG = LoggerFactory.getLogger(RatingController.class);

	private final RatingDAO ratingsDAO;

	public RatingController(RatingDAO ratingsDAO) {
		this.ratingsDAO = ratingsDAO;
	}

	@GetMapping("/ratings")
	public List<Rating> getRatings() {
		LOG.info("Inside get Ratings");
		return ratingsDAO.list();
	}

	@RequestMapping("/ratings/{id}")
	@CircuitBreaker(name = "getRatingById", fallbackMethod = "dummyRecord")
	public ResponseEntity<?> getRating(@PathVariable("id") int id) {
		Rating rating = ratingsDAO.get(id);
		LOG.info("Rating ID is {}", id);
		if (rating == null) {
			LOG.warn("No Rating found for ID {}", id);
			throw new RuntimeException("No Rating found for ID " + id);
		}
		return new ResponseEntity<>(rating, HttpStatus.OK);
	}

	public ResponseEntity<?> dummyRecord(int id, Throwable ex) {
		Rating rating = ratingsDAO.get(id);
		if (rating == null) {
			LOG.warn("Inside Fallback Method for Rating ID {}: {}", id, ex.toString());
			return ResponseEntity.ok()
					.contentType(MediaType.APPLICATION_JSON)
					.body("{\"id\":" + id + ", \"rating\":\"Fallback Rating\"}");
		}
		return new ResponseEntity<>(rating, HttpStatus.OK);
	}

	@RequestMapping("/ratings/zipkin")
	public String zipkinCall() {
		LOG.info("Successfull...Check Zipkin for Details");
		return "Successfull...Check Zipkin for Details";
	}
}
