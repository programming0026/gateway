package com.juniverse.gateway.repository;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;

import com.juniverse.gateway.model.Route;

@Repository
public interface RouteRepository extends ReactiveCrudRepository<Route, Long>{

}
