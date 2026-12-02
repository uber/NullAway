/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.uber.nullaway;

import static org.hamcrest.CoreMatchers.instanceOf;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.Assert.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;

@RunWith(JUnit4.class)
public class DummyOptionsConfigTest {

  DummyOptionsConfig dummyOptionsConfig;

  @Before
  public void setup() {
    dummyOptionsConfig = new DummyOptionsConfig();
  }

  @Test
  public void allDeclaredMethodsThrowIllegalStateException() {
    // DummyOptionsConfig is expected to throw a runtime exception if ever used (see documentation
    // on that class)
    // this test guarantees that all methods declared in the class throw the exception
    Class<? extends DummyOptionsConfig> klass = dummyOptionsConfig.getClass();
    for (Method method : klass.getDeclaredMethods()) {
      if (method.getName().contains("jacocoInit")) {
        // Declared method added by jacoco coverage reporting (via reflection?). Plots within
        // plots...
        continue;
      }
      Class<?>[] parameterTypes = method.getParameterTypes();
      Object[] nullParams = Arrays.stream(parameterTypes).map((t) -> null).toArray();
      Exception reflectionException =
          assertThrows(
              InvocationTargetException.class,
              () -> {
                method.invoke(dummyOptionsConfig, nullParams);
              },
              String.format(
                  "Expected method DummyOptionsConfig.%s to fail with IllegalStateException.",
                  method.getName()));
      // The real exception, not wrapped by reflection exceptions
      Throwable cause = reflectionException.getCause();
      assertThat(cause, instanceOf(IllegalStateException.class));
      IllegalStateException exception = (IllegalStateException) cause;
      assertEquals(DummyOptionsConfig.ERROR_MESSAGE, exception.getMessage());
    }
  }
}
