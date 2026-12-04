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

import com.google.auto.service.AutoService;
import com.google.errorprone.BugPattern;
import com.google.errorprone.BugPattern.SeverityLevel;
import com.google.errorprone.VisitorState;
import com.google.errorprone.bugpatterns.BugChecker;
import com.google.errorprone.matchers.Description;
import com.google.errorprone.util.ASTHelpers;
import com.sun.source.tree.ClassTree;
import com.sun.tools.javac.code.Symbol;
import javax.lang.model.element.NestingKind;

/**
 * Checks that every top-level class is explicitly null-marked or is inside a null-marked package or
 * module.
 */
@AutoService(BugChecker.class)
@BugPattern(
    severity = SeverityLevel.SUGGESTION,
    summary =
        "Top-level classes must either be directly annotated with @NullMarked/@NullUnmarked,"
            + " be in a package that is explicitly @NullMarked/@NullUnmarked,"
            + " or be in a module that is explicitly @NullMarked.")
public final class RequireExplicitNullMarking extends BugChecker
    implements BugChecker.ClassTreeMatcher {

  @Override
  public Description matchClass(ClassTree classTree, VisitorState state) {
    SeverityLevel severityLevel = state.severityMap().get(this.getClass().getSimpleName());
    // If the severity is SUGGESTION, we do not want to report a match, to avoid noisy NOTE-level
    // messages from javac.
    if (SeverityLevel.SUGGESTION.equals(severityLevel)) {
      return Description.NO_MATCH;
    }
    Symbol.ClassSymbol classSymbol = ASTHelpers.getSymbol(classTree);
    if (classSymbol == null) {
      return Description.NO_MATCH;
    }
    if (classSymbol.getNestingKind() != NestingKind.TOP_LEVEL) {
      return Description.NO_MATCH;
    }
    for (Symbol symbol = classSymbol; symbol != null; symbol = symbol.getEnclosingElement()) {
      if (hasNullMarkedOrNullUnmarkedAnnotation(symbol)) {
        return Description.NO_MATCH;
      }
    }
    return describeMatch(classTree);
  }

  private static boolean hasNullMarkedOrNullUnmarkedAnnotation(Symbol symbol) {
    return ASTHelpers.hasDirectAnnotationWithSimpleName(symbol, "NullMarked")
        || ASTHelpers.hasDirectAnnotationWithSimpleName(symbol, "NullUnmarked");
  }

  @Override
  public String linkUrl() {
    return "https://github.com/uber/NullAway/wiki/JSpecify-Support#requireexplicitnullmarking-checker";
  }
}
