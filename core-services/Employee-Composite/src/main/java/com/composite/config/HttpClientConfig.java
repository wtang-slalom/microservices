package com.composite.config;

import com.composite.clients.EmployeeDetailsServiceClient;
import com.composite.clients.RatingServiceClient;
import com.composite.clients.SalaryServiceClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Scope;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

@Configuration
public class HttpClientConfig {

	@Bean
	@Primary
	@Scope("prototype")
	public RestClient.Builder restClientBuilder(
			RestClientBuilderConfigurer configurer,
			@Qualifier("bearerTokenForwardingInterceptor") ClientHttpRequestInterceptor bearerInterceptor) {
		return configurer.configure(RestClient.builder())
				.requestInterceptor(bearerInterceptor);
	}

	@Bean("loadBalancedRestClientBuilder")
	@LoadBalanced
	@Scope("prototype")
	public RestClient.Builder loadBalancedRestClientBuilder(
			RestClientBuilderConfigurer configurer,
			@Qualifier("bearerTokenForwardingInterceptor") ClientHttpRequestInterceptor bearerInterceptor) {
		return configurer.configure(RestClient.builder())
				.requestInterceptor(bearerInterceptor);
	}

	@Bean
	public SalaryServiceClient salaryServiceClient(
			@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder lbBuilder,
			RestClient.Builder directBuilder,
			@Value("${app.clients.load-balanced:true}") boolean loadBalanced,
			@Value("${app.clients.employee-salary.base-url:http://employee-salary}") String salaryBaseUrl) {
		return createClient(loadBalanced ? lbBuilder : directBuilder, salaryBaseUrl, SalaryServiceClient.class);
	}

	@Bean
	public EmployeeDetailsServiceClient employeeDetailsServiceClient(
			@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder lbBuilder,
			RestClient.Builder directBuilder,
			@Value("${app.clients.load-balanced:true}") boolean loadBalanced,
			@Value("${app.clients.employee-details.base-url:http://employee-details}") String detailsBaseUrl) {
		return createClient(loadBalanced ? lbBuilder : directBuilder, detailsBaseUrl, EmployeeDetailsServiceClient.class);
	}

	@Bean
	public RatingServiceClient ratingServiceClient(
			@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder lbBuilder,
			RestClient.Builder directBuilder,
			@Value("${app.clients.load-balanced:true}") boolean loadBalanced,
			@Value("${app.clients.employee-rating.base-url:http://employee-rating}") String ratingBaseUrl) {
		return createClient(loadBalanced ? lbBuilder : directBuilder, ratingBaseUrl, RatingServiceClient.class);
	}

	private static <T> T createClient(RestClient.Builder builder, String baseUrl, Class<T> clientType) {
		RestClient restClient = builder.baseUrl(baseUrl).build();
		HttpServiceProxyFactory factory = HttpServiceProxyFactory
				.builderFor(RestClientAdapter.create(restClient))
				.build();
		return factory.createClient(clientType);
	}
}
