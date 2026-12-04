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

package com.uber.nullaway.fixserialization.out;

import com.uber.nullaway.fixserialization.Serializer;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;

/**
 * Structured metadata about a nullable expression at an error site, used by the Annotator for
 * automatic code-fix generation.
 *
 * @param expression source text of the nullable expression.
 * @param kind symbol kind (e.g. "field", "parameter", "method").
 * @param enclosingClass serialized enclosing class of the symbol.
 * @param isAnnotated whether the symbol is from annotated code.
 * @param symbol serialized symbol name.
 * @param position source offset of the expression.
 */
public record NullableExpressionInfo(
    String expression,
    String kind,
    String enclosingClass,
    boolean isAnnotated,
    String symbol,
    int position) {

  public void writeXml(XMLStreamWriter writer) throws XMLStreamException {
    writer.writeStartElement("nullableExpressionInfo");
    Serializer.writeTextElement(writer, "expression", expression);
    Serializer.writeTextElement(writer, "kind", kind);
    Serializer.writeTextElement(writer, "class", enclosingClass);
    Serializer.writeTextElement(writer, "isAnnotated", Boolean.toString(isAnnotated));
    Serializer.writeTextElement(writer, "symbol", symbol);
    Serializer.writeTextElement(writer, "position", Integer.toString(position));
    writer.writeEndElement();
  }
}
