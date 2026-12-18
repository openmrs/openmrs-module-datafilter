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
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.hibernate.search.engine.search.predicate.SearchPredicate;
import org.hibernate.search.engine.search.predicate.dsl.SearchPredicateFactory;
import org.openmrs.module.datafilter.FullTextFilterPredicateProvider;

public class PatientIdFullTextFilter implements FullTextFilterPredicateProvider {
	
	@Override
	public SearchPredicate createPredicate(SearchPredicateFactory factory, Map<String, Object> parameters) {
		String field = (String) parameters.get("field");
		Collection<?> ids = (Collection<?>) parameters.get("patientIds");
		if (field == null || ids == null || ids.isEmpty()) {
			return factory.matchNone().toPredicate();
		}
		
		// Existing listeners supply strings. The embedded person ID is an Integer in Core 2.8.
		List<Integer> patientIds = ids.stream().map(id -> Integer.valueOf(id.toString())).collect(Collectors.toList());
		return factory.terms().field(field).matchingAny(patientIds).toPredicate();
	}
}
