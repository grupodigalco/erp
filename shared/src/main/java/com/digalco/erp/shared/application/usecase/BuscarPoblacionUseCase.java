package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.domain.valueobjects.Pais;
import com.digalco.erp.shared.domain.valueobjects.Poblacion;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
import com.digalco.erp.shared.result.Result;

/**
 * Cross-module entry point for the {@code postal-code-lookup} capability.
 * Given a country and a postal code, returns the matching
 * {@link Poblacion} (city, province, country) or a domain error.
 * <p>
 * Concrete orchestrator: {@link BuscarPoblacionUseCaseImpl}, wired by
 * {@code SharedConfiguration} via constructor injection of the
 * {@code PoblacionRepository} port. The use case is consumed by the
 * customer / provider / sales / purchasing business modules when they
 * synchronize entities that carry address fields (RF-4, RF-5, RF-7, RF-8).
 *
 * @see PoblacionRepository
 * @see ErrorPostalCode
 */
public interface BuscarPoblacionUseCase {

    Result<Poblacion, ErrorPostalCode> execute(Pais pais, PostalCode codigoPostal);
}
