/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.datafilter.registration;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.openmrs.module.datafilter.FullTextFilterPredicateProvider;
import org.openmrs.module.datafilter.impl.PatientIdFullTextFilter;
import org.openmrs.util.OpenmrsClassLoader;

@JsonIgnoreProperties("cacheMode")
public class FullTextFilterRegistration extends FilterRegistration<FilterParameter> {
	
	private final FullTextFilterPredicateProvider provider;
	
	@JsonCreator
	public FullTextFilterRegistration(@JsonProperty(value = "implClass", required = true) String implClass)
	        throws ReflectiveOperationException {
		// Sample Patients 1.5 supplies the same field and patientIds parameters, but its
		// factory references Lucene 5 and cannot be loaded by the Core 2.8 class loader.
		if ("org.faimer.module.samplepatients.datafilter.PatientFullTextSearchFilter".equals(implClass)) {
			provider = new PatientIdFullTextFilter();
		} else {
			provider = OpenmrsClassLoader.getInstance().loadClass(implClass)
			        .asSubclass(FullTextFilterPredicateProvider.class).getDeclaredConstructor().newInstance();
		}
	}
	
	public FullTextFilterPredicateProvider getProvider() {
		return provider;
	}
}
