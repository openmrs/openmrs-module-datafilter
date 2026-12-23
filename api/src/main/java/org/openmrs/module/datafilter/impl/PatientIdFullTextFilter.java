/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.datafilter.impl;

import java.util.Collection;
import java.util.stream.Collectors;

import org.hibernate.search.engine.search.predicate.SearchPredicate;
import org.hibernate.search.engine.search.predicate.dsl.SearchPredicateFactory;
import org.openmrs.module.datafilter.FullTextFilter;

public class PatientIdFullTextFilter implements FullTextFilter {
	
	private String field;
	
	private Collection<Integer> patientIds;
	
	public void setField(String field) {
		this.field = field;
	}
	
	public void setPatientIds(Collection<String> patientIds) {
		// OpenMRS indexes the embedded person ID as an integer in Hibernate Search 6.
		this.patientIds = patientIds.stream().map(Integer::valueOf).collect(Collectors.toList());
	}
	
	@Override
	public SearchPredicate getFilter(SearchPredicateFactory factory) {
		return factory.terms().field(field).matchingAny(patientIds).toPredicate();
	}
}
