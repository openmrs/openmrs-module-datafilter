/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.datafilter.impl.api.db.hibernate;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.openmrs.module.datafilter.DataFilterConstants.BYPASS_PRIV_SUFFIX;
import static org.openmrs.module.datafilter.impl.ImplConstants.ENC_TYPE_PRIV_BASED_FILTER_NAME_ENCOUNTER;
import static org.openmrs.module.datafilter.impl.ImplConstants.ENC_TYPE_PRIV_BASED_FILTER_NAME_PREFIX;
import static org.openmrs.module.datafilter.impl.ImplConstants.LOCATION_BASED_FILTER_NAME_ENCOUNTER;
import static org.openmrs.module.datafilter.impl.ImplConstants.LOCATION_BASED_FILTER_NAME_PREFIX;
import static org.mockito.Mockito.when;

import java.util.Collection;
import java.util.Collections;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.type.ManyToOneType;
import org.hibernate.type.Type;
import org.hibernate.type.TypeFactory;
import org.junit.After;
import org.junit.Before;
import org.junit.Ignore;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.ExpectedException;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.MockitoJUnitRunner;
import org.openmrs.Encounter;
import org.openmrs.EncounterType;
import org.openmrs.Location;
import org.openmrs.Obs;
import org.openmrs.Patient;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.Visit;
import org.openmrs.api.db.AdministrationDAO;
import org.openmrs.api.context.Context;
import org.openmrs.api.context.ContextAuthenticationException;
import org.openmrs.api.context.Daemon;
import org.openmrs.module.datafilter.DataFilterConstants;
import org.openmrs.module.datafilter.Util;
import org.openmrs.module.datafilter.impl.AccessUtil;
import org.openmrs.module.datafilter.impl.ImplConstants;

@RunWith(MockitoJUnitRunner.Silent.class)
public class AccessInterceptorTest {
	
	@Mock
	private MockedStatic<Context> contextMock;
	
	@Mock
	private MockedStatic<AccessUtil> accessUtilMock;
	
	@Mock
	private MockedStatic<Util> utilMock;
	
	@Mock
	private MockedStatic<Daemon> daemonMock;
	
	private AccessInterceptor interceptor = new AccessInterceptor();
	
	@Rule
	public ExpectedException ee = ExpectedException.none();
	
	private AdministrationDAO adminDAO = null;
	
	private String threadName;
	
	@Before
	public void beforeEachMethod() {
		threadName = Thread.currentThread().getName();
		adminDAO = mock(AdministrationDAO.class);
		when(Context.getRegisteredComponent("adminDAO", AdministrationDAO.class)).thenReturn(adminDAO);
		SessionFactory sf = mock(SessionFactory.class);
		when(sf.getCurrentSession()).thenReturn(mock(Session.class));
		when(Context.getRegisteredComponents(eq(SessionFactory.class))).thenReturn(Collections.singletonList(sf));
		when(Util.skipFilter(anyString())).thenCallRealMethod();
		when(Util.isFilterDisabled(anyString())).thenReturn(false);
		when(adminDAO.getGlobalProperty(eq(ImplConstants.GP_RUN_IN_STRICT_MODE))).thenReturn("true");
	}
	
	@After
	public void after() {
		//Reset
		if (threadName != null) {
			Thread.currentThread().setName(threadName);
		}
	}
	
	@Test
	public void onLoad_shouldFailWithAnExceptionIfTheAuthenticatedUserIsNotAllowedToViewThePatientGettingLoaded() {
		final Integer userId = 1;
		final Integer patientId = 101;
		Collection<String> accessiblePatientIds = Stream.of("1", "4").collect(Collectors.toSet());
		when(Context.getAuthenticatedUser()).thenReturn(new User(userId));
		when(AccessUtil.getAccessiblePersonIds(eq(Location.class))).thenReturn(accessiblePatientIds);
		ee.expect(ContextAuthenticationException.class);
		ee.expectMessage(equalTo(ImplConstants.ILLEGAL_RECORD_ACCESS_MESSAGE));
		interceptor.onLoad(new Patient(), patientId, null, null, null);
	}
	
	@Test
	public void onLoad_shouldPassIfTheAuthenticatedUserIsAllowedToViewThePatientGettingLoaded() {
		final Integer userId = 1;
		final Integer patientId = 101;
		Collection<String> accessiblePatientIds = Stream.of(patientId.toString()).collect(Collectors.toSet());
		when(Context.getAuthenticatedUser()).thenReturn(new User(userId));
		when(AccessUtil.getAccessiblePersonIds(eq(Location.class))).thenReturn(accessiblePatientIds);
		interceptor.onLoad(new Patient(), patientId, null, null, null);
	}
	
	@Test
	public void onLoad_shouldPassForTheDaemonThread() {
		when(Daemon.isDaemonThread()).thenReturn(true);
		interceptor.onLoad(null, null, null, null, null);
	}
	
	@Test
	public void onLoad_shouldPassForSuperUser() {
		User superUser = mock(User.class);
		when(superUser.isSuperUser()).thenReturn(true);
		when(Context.getAuthenticatedUser()).thenReturn(superUser);
		interceptor.onLoad(new Patient(), null, null, null, null);
	}
	
	@Ignore
	@Test
	public void onLoad_shouldPassForAnyUserWithTheByPassPrivilege() {
		User superUser = mock(User.class);
		when(Context.isAuthenticated()).thenReturn(true);
		when(Context.getAuthenticatedUser()).thenReturn(superUser);
		when(superUser.hasPrivilege(eq(DataFilterConstants.PRIV_BY_PASS))).thenReturn(true);
		interceptor.onLoad(new Patient(), null, null, null, null);
	}
	
	@Test
	public void onLoad_shouldPassIfTheInterceptorIsDisabled() {
		when(adminDAO.getGlobalProperty(eq(ImplConstants.GP_RUN_IN_STRICT_MODE))).thenReturn("false");
		interceptor.onLoad(new Patient(), null, null, null, null);
	}
	
	@Test
	public void onLoad_shouldPassForAnEntityThatIsNotFiltered() {
		interceptor.onLoad(new Role(), null, null, null, null);
	}
	
	@Test
	public void onLoad_shouldPassForAllFilteredTypesIfAllLocationBasedFiltersAreDisabled() {
		User user = mock(User.class);
		when(Util.isFilterDisabled(anyString())).thenReturn(true);
		when(Context.getAuthenticatedUser()).thenReturn(user);
		interceptor.onLoad(new Patient(), null, null, null, null);
	}
	
	@Test
	public void onLoad_shouldFailWithAnExceptionIfTheAuthenticatedUserIsNotAllowedToViewThePrivilegedEncounterGettingLoaded() {
		final Integer userId = 1;
		final Integer encounterId = 101;
		User user = mock(User.class);
		user.setId(userId);
		when(Context.getAuthenticatedUser()).thenReturn(user);
		when(Util.isFilterDisabled(startsWith(LOCATION_BASED_FILTER_NAME_PREFIX))).thenReturn(true);
		final String privilege = "Some Privilege";
		final Integer encounterTypeId = 5000;
		when(AccessUtil.getViewPrivilege(eq(encounterTypeId))).thenReturn(privilege);
		when(user.hasPrivilege(eq(privilege))).thenReturn(false);
		ee.expect(ContextAuthenticationException.class);
		ee.expectMessage(equalTo(ImplConstants.ILLEGAL_RECORD_ACCESS_MESSAGE));
		EncounterType encType = new EncounterType();
		encType.setId(encounterTypeId);
		interceptor.onLoad(new Encounter(), encounterId, new Object[] { encType }, new String[] { "encounterType" },
		    new Type[] { new ManyToOneType((TypeFactory.TypeScope) null, null) });
	}
	
	@Test
	public void onLoad_shouldPassIfAllEncounterTypeViewPrivilegeBasedFiltersAreDisabled() throws Exception {
		User user = mock(User.class);
		when(Util.isFilterDisabled(startsWith(LOCATION_BASED_FILTER_NAME_PREFIX))).thenReturn(true);
		when(Util.isFilterDisabled(startsWith(ENC_TYPE_PRIV_BASED_FILTER_NAME_PREFIX))).thenReturn(true);
		when(Context.getAuthenticatedUser()).thenReturn(user);
		for (Class<?> clazz : AccessInterceptor.encTypeBasedClassAndFiltersMap.keySet()) {
			interceptor.onLoad(clazz.newInstance(), null, null, null, null);
		}
	}
	
	@Test
	public void onLoad_shouldPassIfTheEncounterTypeForTheEncounterHasNoViewPrivilege() {
		User user = mock(User.class);
		when(Util.isFilterDisabled(startsWith(LOCATION_BASED_FILTER_NAME_PREFIX))).thenReturn(true);
		when(Context.getAuthenticatedUser()).thenReturn(user);
		final Integer encounterTypeId = 1;
		when(AccessUtil.getViewPrivilege(eq(encounterTypeId))).thenReturn(null);
		interceptor.onLoad(new Encounter(), null, new Object[] { new EncounterType(encounterTypeId) },
		    new String[] { "encounterType" }, null);
	}
	
	@Test
	public void onLoad_shouldFailIfTheAuthUserIsNotAllowedToViewThePrivilegedObsGettingLoadedAndTheEncTypeIsNotYetLoaded() {
		final Integer userId = 1;
		final Integer obsId = 101;
		final Integer encounterId = 1000;
		User user = mock(User.class);
		user.setId(userId);
		when(Context.getAuthenticatedUser()).thenReturn(user);
		when(Util.isFilterDisabled(startsWith(LOCATION_BASED_FILTER_NAME_PREFIX))).thenReturn(true);
		final String privilege = "Some Privilege";
		final Integer encounterTypeId = 5000;
		when(AccessUtil.getViewPrivilege(eq(encounterTypeId))).thenReturn(privilege);
		when(user.hasPrivilege(eq(privilege))).thenReturn(false);
		ee.expect(ContextAuthenticationException.class);
		ee.expectMessage(equalTo(ImplConstants.ILLEGAL_RECORD_ACCESS_MESSAGE));
		when(AccessUtil.getEncounterTypeId(eq(encounterId))).thenReturn(encounterTypeId);
		interceptor.onLoad(new Obs(), obsId, new Object[] { new Encounter(encounterId) }, new String[] { "encounter" },
		    new Type[] { new ManyToOneType((TypeFactory.TypeScope) null, null) });
	}
	
	@Test
	public void onLoad_shouldFailIfTheAuthUserIsNotAllowedToViewThePrivilegedObsGettingLoadedAndTheEncTypeIsLoaded() {
		final Integer userId = 1;
		final Integer obsId = 101;
		User user = mock(User.class);
		user.setId(userId);
		when(Context.getAuthenticatedUser()).thenReturn(user);
		when(Util.isFilterDisabled(startsWith(LOCATION_BASED_FILTER_NAME_PREFIX))).thenReturn(true);
		final String privilege = "Some Privilege";
		final Integer encounterTypeId = 5000;
		when(AccessUtil.getViewPrivilege(eq(encounterTypeId))).thenReturn(privilege);
		when(user.hasPrivilege(eq(privilege))).thenReturn(false);
		ee.expect(ContextAuthenticationException.class);
		ee.expectMessage(equalTo(ImplConstants.ILLEGAL_RECORD_ACCESS_MESSAGE));
		Encounter e = new Encounter();
		e.setEncounterType(new EncounterType(encounterTypeId));
		interceptor.onLoad(new Obs(), obsId, new Object[] { e }, new String[] { "encounter" },
		    new Type[] { new ManyToOneType((TypeFactory.TypeScope) null, null) });
	}
	
	@Test
	public void onLoad_shouldPassIfTheTheObsBelongsToNoEncounter() {
		when(Util.isFilterDisabled(startsWith(LOCATION_BASED_FILTER_NAME_PREFIX))).thenReturn(true);
		when(AccessUtil.getViewPrivilege(any())).thenReturn("Some Privilege");
		interceptor.onLoad(new Obs(), null, new Object[] { null }, new String[] { "encounter" }, null);
	}
	
	@Test
	public void onLoad_shouldPassIfTheAssociatedEncounterTypeForTheObsEncounterHasNoViewPrivilege() {
		User user = mock(User.class);
		when(Util.isFilterDisabled(startsWith(LOCATION_BASED_FILTER_NAME_PREFIX))).thenReturn(true);
		when(Context.getAuthenticatedUser()).thenReturn(user);
		final Integer encounterId = 101;
		interceptor.onLoad(new Obs(), null, new Object[] { new Encounter(encounterId) }, new String[] { "encounter" }, null);
	}
	
	@Test
	public void onLoad_shouldPassIfTheAuthenticatedUserIsAllowedToViewThePatientVisitGettingLoaded() {
		final Integer patientId = 101;
		Collection<String> accessiblePatientIds = Stream.of(patientId.toString()).collect(Collectors.toSet());
		when(Context.getAuthenticatedUser()).thenReturn(new User());
		when(AccessUtil.getAccessiblePersonIds(eq(Location.class))).thenReturn(accessiblePatientIds);
		interceptor.onLoad(new Visit(), null, new Object[] { new Patient(patientId) }, new String[] { "patient" }, null);
	}
	
	@Test
	public void onLoad_shouldPassIfTheAuthenticatedUserIsAllowedToViewThePatientEncounterGettingLoaded() {
		final Integer patientId = 101;
		Collection<String> accessiblePatientIds = Stream.of(patientId.toString()).collect(Collectors.toSet());
		when(Util.isFilterDisabled(startsWith(ENC_TYPE_PRIV_BASED_FILTER_NAME_PREFIX))).thenReturn(true);
		when(Context.getAuthenticatedUser()).thenReturn(new User());
		when(AccessUtil.getAccessiblePersonIds(eq(Location.class))).thenReturn(accessiblePatientIds);
		interceptor.onLoad(new Encounter(), null, new Object[] { new Patient(101) }, new String[] { "patient" }, null);
	}
	
	@Test
	public void onLoad_shouldPassIfTheAuthenticatedUserIsAllowedToViewTheObsGettingLoaded() {
		final Integer patientId = 101;
		Collection<String> accessiblePatientIds = Stream.of(patientId.toString()).collect(Collectors.toSet());
		when(Util.isFilterDisabled(startsWith(ENC_TYPE_PRIV_BASED_FILTER_NAME_PREFIX))).thenReturn(true);
		when(Context.getAuthenticatedUser()).thenReturn(new User());
		when(AccessUtil.getAccessiblePersonIds(eq(Location.class))).thenReturn(accessiblePatientIds);
		interceptor.onLoad(new Obs(), null, new Object[] { new Patient(patientId) }, new String[] { "person" }, null);
	}
	
	@Test
	public void onLoad_shouldPassForAnyUserWithTheIndividualFilterByPassPrivileges() {
		when(Context.isAuthenticated()).thenReturn(true);
		when(Context.hasPrivilege(LOCATION_BASED_FILTER_NAME_ENCOUNTER + BYPASS_PRIV_SUFFIX)).thenReturn(true);
		when(Context.hasPrivilege(ENC_TYPE_PRIV_BASED_FILTER_NAME_ENCOUNTER + BYPASS_PRIV_SUFFIX)).thenReturn(true);
		interceptor.onLoad(new Encounter(), null, null, null, null);
	}
	
	@Test
	public void onLoad_shouldPassWhenLoadingAnEntityFromAHibernateSearchIndexLoaderThread() {
		Thread.currentThread().setName("Hibernate Search - Mass indexing - PersonName - Entity loading - 0");
		interceptor.onLoad(new Encounter(), null, null, null, null);
	}
	
}
