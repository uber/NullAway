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

package com.uber.nullaway.fixserialization.location;

import static com.uber.nullaway.NullabilityUtil.castToNonNull;

import com.google.common.base.Preconditions;
import com.google.errorprone.util.ASTHelpers;
import com.sun.tools.javac.code.Symbol;
import com.uber.nullaway.fixserialization.Serializer;
import com.uber.nullaway.fixserialization.adapters.SerializationAdapter;
import java.net.URI;
import java.nio.file.Path;
import javax.lang.model.element.ElementKind;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import org.jspecify.annotations.Nullable;

/** abstract base class for {@link SymbolLocation}. */
public abstract class AbstractSymbolLocation implements SymbolLocation {

  /** Element kind of the targeted symbol */
  protected final ElementKind type;

  /** Path of the file containing the symbol, if available. */
  protected final @Nullable Path path;

  /** Enclosing class of the symbol. */
  protected final Symbol.ClassSymbol enclosingClass;

  public AbstractSymbolLocation(ElementKind type, Symbol target) {
    Preconditions.checkArgument(
        type.equals(target.getKind()),
        "Cannot instantiate element of type: %s with location type of: %s.",
        target.getKind(),
        type);
    this.type = type;
    this.enclosingClass = castToNonNull(ASTHelpers.enclosingClass(target));
    URI pathInURI = enclosingClass.sourcefile != null ? enclosingClass.sourcefile.toUri() : null;
    this.path = Serializer.pathToSourceFileFromURI(pathInURI);
  }

  @Override
  public void writeXmlFields(XMLStreamWriter writer, SerializationAdapter adapter)
      throws XMLStreamException {
    String[] infos = tabSeparatedToString(adapter).split("\t", -1);
    Serializer.writeTextElement(writer, "target_kind", infos[0]);
    Serializer.writeTextElement(writer, "target_class", infos[1]);
    Serializer.writeTextElement(writer, "target_method", infos[2]);
    Serializer.writeTextElement(writer, "target_param", infos[3]);
    Serializer.writeTextElement(writer, "target_index", infos[4]);
    Serializer.writeTextElement(writer, "target_path", infos[5]);
  }
}
