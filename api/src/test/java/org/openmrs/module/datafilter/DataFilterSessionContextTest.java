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

import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.hibernate.Session;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.MockitoJUnitRunner;
import org.openmrs.api.context.Context;
import org.openmrs.api.context.Daemon;
import org.openmrs.module.datafilter.registration.HibernateFilterRegistration;

@RunWith(MockitoJUnitRunner.Silent.class)
public class DataFilterSessionContextTest {
	
	@Mock
	private MockedStatic<Daemon> daemonMock;
	
	@Mock
	private MockedStatic<Context> contextMock;
	
	@Mock
	private MockedStatic<Util> utilMock;
	
	@Mock
	private SessionFactoryImplementor sfImpl;
	
	@Test
	public void currentSession_shouldSkipIfTheMethodHasAlreadyBeenCalledOnTheCurrentThread() {
		
		Session mockSession = mock(Session.class);
		Map<String, Object> sessionProperties = new HashMap<>();
		sessionProperties.put(DataFilterConstants.MODULE_ID + "filters.applied", "true");
		sessionProperties.put(DataFilterConstants.MODULE_ID + "filters.user", "anonymous");
		when(mockSession.getProperties()).thenReturn(sessionProperties);
		
		DataFilterSessionContext sessionContext = new DataFilterSessionContext(sfImpl) {
			
			@Override
			Session currentSessionInternal() {
				return mockSession;
			}
		};
		
		try (Session ignored = sessionContext.currentSession()) {
			utilMock.verifyNoInteractions();
		}
	}
	
	@Test
	public void currentSession_shouldReapplyFiltersWhenTheIdentityChanges() {
		Session mockSession = mock(Session.class);
		Map<String, Object> sessionProperties = new HashMap<>();
		sessionProperties.put(DataFilterConstants.MODULE_ID + "filters.applied", "true");
		sessionProperties.put(DataFilterConstants.MODULE_ID + "filters.user", "previous-user");
		when(mockSession.getProperties()).thenReturn(sessionProperties);
		DataFilterSessionContext sessionContext = new DataFilterSessionContext(sfImpl) {
			
			@Override
			Session currentSessionInternal() {
				return mockSession;
			}
		};
		try (Session ignored = sessionContext.currentSession()) {
			verify(mockSession).setProperty(DataFilterConstants.MODULE_ID + "filters.user", "anonymous");
			verify(mockSession).setProperty(DataFilterConstants.MODULE_ID + "filters.applied", "true");
		}
	}
	
	@Test
	public void currentSession_shouldNotSkipIfTheMethodHasNotYetBeenCalledOnTheCurrentThread() {
		final Session mockSession = mock(Session.class);
		when(mockSession.getProperties()).thenReturn(mock(Map.class));
		
		DataFilterSessionContext sessionContext = new DataFilterSessionContext(sfImpl) {
			
			@Override
			Session currentSessionInternal() {
				return mockSession;
			}
		};
		
		try (Session ignored = sessionContext.currentSession()) {
			verify(mockSession, times(1)).setProperty(eq(DataFilterConstants.MODULE_ID + "filters.applied"), eq("true"));
		}
	}
	
	@Test
	public void currentSession_shouldSkipIfTheMethodIsCalledOnADaemonThread() {
		when(Daemon.isDaemonThread()).thenReturn(true);
		HibernateFilterRegistration registration = new HibernateFilterRegistration();
		registration.setName("testFilter");
		when(Util.getHibernateFilterRegistrations()).thenReturn(java.util.Collections.singletonList(registration));
		
		final Session mockSession = mock(Session.class);
		when(mockSession.getProperties()).thenReturn(mock(Map.class));
		
		DataFilterSessionContext sessionContext = new DataFilterSessionContext(sfImpl) {
			
			@Override
			Session currentSessionInternal() {
				return mockSession;
			}
		};
		
		try (Session ignored = sessionContext.currentSession()) {
			verify(mockSession).disableFilter("testFilter");
		}
	}
	
}
