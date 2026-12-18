/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.datafilter;

import static org.openmrs.module.datafilter.DataFilterConstants.MODULE_ID;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.hibernate.search.engine.search.predicate.SearchPredicate;
import org.hibernate.search.engine.search.predicate.dsl.SearchPredicateFactory;
import org.openmrs.api.context.Context;
import org.openmrs.api.context.Daemon;
import org.openmrs.api.db.hibernate.search.SearchAndEntityCollection;
import org.openmrs.api.db.hibernate.search.SearchCreatedEvent;
import org.openmrs.module.datafilter.registration.FullTextFilterRegistration;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Component;

@Component(MODULE_ID + "FullTextQueryCreatedEventListener")
public class FullTextQueryCreatedEventListener implements ApplicationListener<SearchCreatedEvent> {
	
	@Override
	public void onApplicationEvent(SearchCreatedEvent event) {
		if (Daemon.isDaemonThread()) {
			return;
		}
		
		SearchAndEntityCollection<?> search = (SearchAndEntityCollection<?>) event.getSource();
		for (FullTextFilterRegistration registration : Util.getFullTextFilterRegistrations()) {
			if (Collections.disjoint(search.getEntityCollection(), registration.getTargetClasses())
			        || Util.skipFilter(registration.getName())) {
				continue;
			}
			
			List<Map<String, Object>> alternatives = new ArrayList<>();
			for (Class<?> entity : search.getEntityCollection()) {
				if (registration.getTargetClasses().contains(entity)) {
					Map<String, Object> parameters = new HashMap<>();
					if (enableFilter(registration, entity, parameters)) {
						alternatives.add(parameters);
					}
				}
			}
			if (!alternatives.isEmpty()) {
				addFilter(search, registration.getProvider(), alternatives);
			}
		}
	}
	
	private boolean enableFilter(FullTextFilterRegistration registration, Class<?> entity, Map<String, Object> parameters) {
		String name = registration.getName();
		DataFilterContext context = new FullTextDataFilterContext(name, Collections.singletonMap(name, parameters), entity);
		for (DataFilterListener listener : Context.getRegisteredComponents(DataFilterListener.class)) {
			if (listener.supports(name)) {
				return listener.onEnableFilter(context);
			}
		}
		if (registration.getParameters() != null && !registration.getParameters().isEmpty()) {
			throw new IllegalStateException("Missing data filter listener for " + name);
		}
		return true;
	}
	
	private void addFilter(SearchAndEntityCollection<?> search, FullTextFilterPredicateProvider provider,
	        List<Map<String, Object>> alternatives) {
		Function<SearchPredicateFactory, SearchPredicate> previous = search.getFinalPredicate();
		search.setFinalPredicate(factory -> factory.bool().with(root -> {
			if (previous != null) {
				root.must(previous.apply(factory));
			}
			// A registration can target different ID fields in the same search scope.
			root.filter(factory.bool().with(fields -> {
				for (Map<String, Object> parameters : alternatives) {
					fields.should(provider.createPredicate(factory, parameters));
				}
			}));
		}).toPredicate());
	}
}
