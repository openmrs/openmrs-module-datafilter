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

import static org.junit.Assert.assertEquals;

import java.util.Arrays;

import org.hibernate.SessionFactory;
import org.hibernate.search.mapper.orm.Search;
import org.hibernate.search.mapper.orm.session.SearchSession;
import org.junit.Test;
import org.openmrs.PatientIdentifier;
import org.openmrs.PersonName;
import org.openmrs.api.context.Context;
import org.openmrs.api.db.hibernate.search.SearchCreatedEvent;
import org.openmrs.api.db.hibernate.search.SearchQueryContributor;
import org.openmrs.api.db.hibernate.search.session.EventPublisherDelegatingSearchSession;
import org.openmrs.api.db.hibernate.search.session.SearchSessionFactory;
import org.openmrs.module.datafilter.impl.BaseFilterTest;
import org.openmrs.module.datafilter.impl.ImplConstants;
import org.springframework.beans.factory.annotation.Autowired;

public class FullTextQueryCreatedEventListenerTest extends BaseFilterTest {
	
	@Autowired
	private SessionFactory sessionFactory;
	
	@Autowired
	private SearchSessionFactory searchSessionFactory;
	
	@Test
	public void onApplicationEvent_shouldFilterBothIdFieldsInAMultiEntitySearch() {
		updateSearchIndex();
		reloginAs("dyorke", "test");
		
		// Only patient 1001 is accessible, with one name and one identifier.
		SearchSession session = searchSessionFactory.getSearchSession();
		assertEquals(2, session.search(Arrays.asList(PersonName.class, PatientIdentifier.class)).where(f -> f.matchAll())
		        .fetchTotalHitCount());
	}
	
	@Test
	public void onApplicationEvent_shouldKeepEarlierRestrictionsWhenApplyingOrBypassingTheFilter() {
		updateSearchIndex();
		reloginAs("dyorke", "test");
		
		// Name 2002 belongs to patient 1002, outside the user's assigned location.
		SearchSession session = new EventPublisherDelegatingSearchSession(Search.session(sessionFactory.getCurrentSession()),
		        event -> {
			        SearchCreatedEvent search = (SearchCreatedEvent) event;
			        SearchQueryContributor query = (SearchQueryContributor) search.getSource();
			        query.setFinalPredicate(f -> f.id().matching(2002).toPredicate());
			        new FullTextQueryCreatedEventListener().onApplicationEvent(search);
		        });
		assertEquals(0, session.search(PersonName.class).where(f -> f.matchAll()).fetchTotalHitCount());
		
		String bypass = ImplConstants.LOCATION_BASED_FULL_TEXT_FILTER_NAME_PATIENT + DataFilterConstants.BYPASS_PRIV_SUFFIX;
		Context.addProxyPrivilege(bypass);
		try {
			assertEquals(1, session.search(PersonName.class).where(f -> f.matchAll()).fetchTotalHitCount());
		}
		finally {
			Context.removeProxyPrivilege(bypass);
		}
	}
}
