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

import static org.junit.Assert.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.function.Function;

import org.hibernate.search.engine.search.predicate.SearchPredicate;
import org.hibernate.search.engine.search.predicate.dsl.SearchPredicateFactory;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.openmrs.PersonName;
import org.openmrs.api.context.Context;
import org.openmrs.api.db.hibernate.search.SearchAndEntityCollection;
import org.openmrs.api.db.hibernate.search.SearchCreatedEvent;
import org.openmrs.api.db.hibernate.search.SearchQueryContributor;
import org.openmrs.module.datafilter.impl.PatientIdFullTextFilter;
import org.openmrs.module.datafilter.registration.FullTextFilterRegistration;

import com.fasterxml.jackson.databind.ObjectMapper;

public class FullTextQueryCreatedEventListenerTest {
	
	@Test
	public void shouldReadLegacySamplePatientsRegistrationWithoutLoadingLucene5() throws Exception {
		String json = "{\"implClass\":\"org.faimer.module.samplepatients.datafilter.PatientFullTextSearchFilter\","
		        + "\"cacheMode\":\"NONE\"}";
		FullTextFilterRegistration filter = new ObjectMapper().readValue(json, FullTextFilterRegistration.class);
		assertSame(PatientIdFullTextFilter.class, filter.getProvider().getClass());
	}
	
	@Test
	public void shouldRespectFilterBypassAndKeepExistingPredicates() {
		FullTextFilterRegistration filter = Util.getFullTextFilterRegistrations().get(0);
		SearchQueryContributor contributor = mock(SearchQueryContributor.class);
		SearchAndEntityCollection<PersonName> search = new SearchAndEntityCollection<>(contributor,
		        Collections.singleton(PersonName.class));
		Function<SearchPredicateFactory, SearchPredicate> previous = factory -> factory.matchNone().toPredicate();
		when(contributor.getFinalPredicate()).thenReturn(previous);
		FullTextQueryCreatedEventListener listener = new FullTextQueryCreatedEventListener();
		try (MockedStatic<Context> context = Mockito.mockStatic(Context.class);
		        MockedStatic<Util> util = Mockito.mockStatic(Util.class)) {
			when(Util.getFullTextFilterRegistrations()).thenReturn(Collections.singletonList(filter));
			when(Util.skipFilter(filter.getName())).thenCallRealMethod();
			when(Context.isAuthenticated()).thenReturn(true);
			when(Context.hasPrivilege(filter.getName() + DataFilterConstants.BYPASS_PRIV_SUFFIX)).thenReturn(true);
			listener.onApplicationEvent(new SearchCreatedEvent(search));
			Mockito.verify(contributor, Mockito.never()).setFinalPredicate(Mockito.any());
			assertSame(previous, search.getFinalPredicate());
		}
	}
}
