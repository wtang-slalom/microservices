package com.salary.config;

import com.salary.clients.EmployeeDetailsClient;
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
    public EmployeeDetailsClient employeeDetailsClient(
            @Qualifier("loadBalancedRestClientBuilder") RestClient.Builder lbBuilder,
            RestClient.Builder directBuilder,
            @Value("${app.clients.load-balanced:true}") boolean loadBalanced,
            @Value("${app.clients.employee-details.base-url:http://employee-details}") String detailsBaseUrl) {
        RestClient.Builder chosen = loadBalanced ? lbBuilder : directBuilder;
        RestClient restClient = chosen.baseUrl(detailsBaseUrl).build();
        HttpServiceProxyFactory factory = HttpServiceProxyFactory
                .builderFor(RestClientAdapter.create(restClient))
                .build();
        return factory.createClient(EmployeeDetailsClient.class);
    }
}
