package com.goldensales.sales.client;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class CustomerClient {

    private final RestClient restClient;

    public CustomerClient(@Qualifier("customerRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public CustomerDetails getCustomer(Long customerId) {
        CustomerDetails customer;
        try {
            customer = restClient.get()
                    .uri("/api/customers/{id}", customerId)
                    .retrieve()
                    .body(CustomerDetails.class);
        } catch (HttpClientErrorException.NotFound exception) {
            throw new InvalidReferenceException(
                    HttpStatus.UNPROCESSABLE_ENTITY.value(),
                    "Customer " + customerId + " does not exist or is inactive");
        } catch (RestClientException exception) {
            throw new DownstreamServiceException("Unable to retrieve customer details", exception);
        }

        if (customer == null || customer.id() == null) {
            throw new DownstreamServiceException("Customer service returned incomplete customer data");
        }
        if (Boolean.FALSE.equals(customer.active())) {
            throw new InvalidReferenceException(
                    HttpStatus.UNPROCESSABLE_ENTITY.value(),
                    "Customer " + customerId + " is inactive");
        }
        return customer;
    }

    public record CustomerDetails(Long id, String name, Boolean active) {
    }
}
