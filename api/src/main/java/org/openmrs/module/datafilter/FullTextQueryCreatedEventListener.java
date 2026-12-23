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
import org.openmrs.module.datafilter.registration.FilterParameter;
import org.openmrs.module.datafilter.registration.FullTextFilterRegistration;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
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
			if (Collections.disjoint(registration.getTargetClasses(), search.getEntityCollection())
			        || Util.skipFilter(registration.getName())) {
				continue;
			}
			
			List<FullTextFilter> filters = new ArrayList<>();
			for (Class<?> entityClass : search.getEntityCollection()) {
				if (registration.getTargetClasses().contains(entityClass)) {
					FullTextFilter filter = createFilter(registration, entityClass);
					if (filter != null) {
						filters.add(filter);
					}
				}
			}
			
			if (!filters.isEmpty()) {
				Function<SearchPredicateFactory, SearchPredicate> previous = search.getFinalPredicate();
				search.setFinalPredicate(factory -> factory.bool().with(root -> {
					if (previous != null) {
						root.must(previous.apply(factory));
					}
					// The same registration can use different ID fields on different indexes.
					root.filter(factory.or().with(any -> {
						for (FullTextFilter filter : filters) {
							any.add(filter.getFilter(factory));
						}
					}));
				}).toPredicate());
			}
		}
	}
	
	private FullTextFilter createFilter(FullTextFilterRegistration registration, Class<?> entityClass) {
		String name = registration.getName();
		Map<String, Object> parameters = new HashMap<>();
		DataFilterContext context = new FullTextDataFilterContext(name, Collections.singletonMap(name, parameters),
		        entityClass);
		for (DataFilterListener listener : Context.getRegisteredComponents(DataFilterListener.class)) {
			if (listener.supports(name)) {
				if (!listener.onEnableFilter(context)) {
					return null;
				}
				break;
			}
		}
		
		BeanWrapper filter = new BeanWrapperImpl(registration.getImplClass());
		if (registration.getParameters() != null) {
			for (FilterParameter parameter : registration.getParameters()) {
				filter.setPropertyValue(parameter.getName(), parameters.get(parameter.getName()));
			}
		}
		return (FullTextFilter) filter.getWrappedInstance();
	}
}
