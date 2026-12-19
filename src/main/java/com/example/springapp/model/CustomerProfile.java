package com.example.springapp.model;

/** A customer's postal address and occupation. Every part is optional (null when not given). */
public record CustomerProfile(String street, String postalCode, String city, String country, String occupation) {

    public static final CustomerProfile EMPTY = new CustomerProfile(null, null, null, null, null);
}
