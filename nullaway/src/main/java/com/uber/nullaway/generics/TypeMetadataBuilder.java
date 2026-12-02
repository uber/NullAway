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

package com.uber.nullaway.generics;

import com.sun.tools.javac.code.Attribute;
import com.sun.tools.javac.code.BoundKind;
import com.sun.tools.javac.code.Symbol;
import com.sun.tools.javac.code.Type;
import com.sun.tools.javac.code.TypeMetadata;
import com.sun.tools.javac.util.ListBuffer;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;

/**
 * Abstracts over the different APIs for building {@link TypeMetadata} objects in different JDK
 * versions.
 */
public interface TypeMetadataBuilder {
  /** The TypeMetadataBuilder to be used for the current JDK version. */
  TypeMetadataBuilder TYPE_METADATA_BUILDER =
      Runtime.version().feature() >= 21
          ? new JDK21TypeMetadataBuilder()
          : new JDK17AndEarlierTypeMetadataBuilder();

  TypeMetadata create(com.sun.tools.javac.util.List<Attribute.TypeCompound> attrs);

  /**
   * Returns {@code typeToBeCloned} with {@code metaData}, without sharing mutable type-variable
   * state with {@code typeToBeCloned}.
   *
   * <p>javac's metadata APIs normally return delegating wrappers for {@link Type.TypeVar} and
   * {@link Type.CapturedType}. Implementations must first detach those types so later upper-bound
   * mutation through the returned wrapper cannot affect compiler-owned types.
   */
  Type cloneTypeWithMetadata(Type typeToBeCloned, TypeMetadata metaData);

  Type.ClassType createClassType(Type baseType, Type enclosingType, List<Type> typeArgs);

  Type.ArrayType createArrayType(Type.ArrayType baseType, Type elementType);

  Type.WildcardType createWildcardType(Type.WildcardType baseType, Type boundType);

  /**
   * Creates a mutable type variable that is detached from {@code baseType}, with {@code upperBound}
   * as its upper bound.
   *
   * <p>Metadata must not be cloned directly from {@code baseType}. For type variables, javac's
   * metadata APIs return a wrapper whose upper-bound getter and setter delegate to their receiver.
   * The receiver must therefore be detached first, or mutating the apparent copy would mutate
   * compiler-owned state.
   */
  Type.TypeVar createDetachedTypeVar(Type.TypeVar baseType, Type upperBound);

  /**
   * Creates a captured type detached from {@code baseType}, with {@code wildcard} as its backing
   * wildcard and {@code upperBound} as its upper bound.
   *
   * <p>As with {@link #createDetachedTypeVar}, metadata may only be attached after constructing a
   * detached receiver, because the resulting wrapper delegates upper-bound access and mutation to
   * that receiver.
   */
  Type.CapturedType createDetachedCapturedType(
      Type.CapturedType baseType, Type.WildcardType wildcard, Type upperBound);

  /**
   * Returns a safe receiver for javac's metadata-cloning APIs.
   *
   * <p>Only type variables and captures require detaching; metadata wrappers for other type
   * implementations do not delegate mutable upper-bound state to their input.
   */
  private static Type detachMutableTypeForMetadata(
      TypeMetadataBuilder builder, Type typeToBeCloned) {
    if (typeToBeCloned instanceof Type.CapturedType capturedType) {
      return builder.createDetachedCapturedType(
          capturedType, capturedType.wildcard, capturedType.getUpperBound());
    }
    if (typeToBeCloned instanceof Type.TypeVar typeVariable) {
      return builder.createDetachedTypeVar(typeVariable, typeVariable.getUpperBound());
    }
    return typeToBeCloned;
  }

  /**
   * Creates a metadata-free type variable with independent mutable state and javac's expected base
   * type identity.
   */
  private static Type.TypeVar createDetachedTypeVarWithoutMetadata(
      Type.TypeVar originalType, Type upperBound) {
    // This constructor is stable across the supported JDK versions, unlike the constructors that
    // also accept metadata. javac compares type-variable objects by identity in its type relations,
    // so baseType must return the original compiler-owned type variable when javac normalizes this
    // detached view. getUpperBound and setUpperBound remain backed by this new object's own field.
    return new Type.TypeVar(originalType.tsym, upperBound, originalType.lower) {
      @Override
      public Type baseType() {
        return originalType.baseType();
      }
    };
  }

  /**
   * Creates a metadata-free capture with independent mutable state and javac's expected base type
   * identity.
   */
  private static Type.CapturedType createDetachedCapturedTypeWithoutMetadata(
      Type.CapturedType originalType, Type.WildcardType wildcard, Type upperBound) {
    // The symbol-taking constructor changed across supported JDK versions. This older constructor
    // is stable; resetting tsym below preserves the symbol identity of the compiler-owned capture.
    Type.CapturedType detachedType =
        new Type.CapturedType(
            originalType.tsym.name,
            originalType.tsym.owner,
            upperBound,
            originalType.lower,
            wildcard) {
          @Override
          public Type baseType() {
            return originalType.baseType();
          }
        };
    detachedType.tsym = originalType.tsym;
    return detachedType;
  }

  /**
   * Provides implementations for methods under TypeMetadataBuilder compatible with JDK 17 and
   * earlier versions. Uses reflection (MethodHandles) to avoid directly referencing JDK 17-only
   * APIs so the code compiles on newer JDKs.
   */
  class JDK17AndEarlierTypeMetadataBuilder implements TypeMetadataBuilder {
    private static final MethodHandle annotationsCtorHandle = createAnnotationsCtorHandle();
    private static final MethodHandle typeMetadataCtorHandle = createTypeMetadataCtorHandle();

    private static final MethodHandle cloneWithMetadataHandle =
        createVirtualMethodHandle(Type.class, TypeMetadata.class, Type.class, "cloneWithMetadata");
    private static final MethodHandle getMetadataHandleV17 = createGetMetadataHandleV17();
    private static final MethodHandle classTypeCtorHandleV17 = createClassTypeCtorHandleV17();
    private static final MethodHandle arrayTypeCtorHandleV17 = createArrayTypeCtorHandleV17();
    private static final MethodHandle wildcardTypeCtorHandleV17 = createWildcardTypeCtorHandleV17();

    private static MethodHandles.Lookup privLookup(Class<?> cls) {
      try {
        return MethodHandles.privateLookupIn(cls, MethodHandles.lookup());
      } catch (IllegalAccessException e) {
        throw new RuntimeException(e);
      }
    }

    private static MethodHandle createAnnotationsCtorHandle() {
      try {
        MethodHandles.Lookup lookup = privLookup(TypeMetadata.Annotations.class);
        MethodType mt =
            MethodType.methodType(
                void.class, // constructor
                com.sun.tools.javac.util.List.class);
        return lookup.findConstructor(TypeMetadata.Annotations.class, mt);
      } catch (NoSuchMethodException | IllegalAccessException e) {
        throw new RuntimeException(e);
      }
    }

    private static MethodHandle createTypeMetadataCtorHandle() {
      try {
        // try to get the constructor that takes a TypeMetadata.Annotations object as a parameter
        MethodHandles.Lookup lookup = privLookup(TypeMetadata.class);
        MethodType mt =
            MethodType.methodType(
                void.class, // constructor
                TypeMetadata.Annotations.class);
        return lookup.findConstructor(TypeMetadata.class, mt);
      } catch (NoSuchMethodException | IllegalAccessException e) {
        // on JDK 11 the parameter type was TypeMetadata.Entry, try that as a fallback
        try {
          MethodHandles.Lookup lookup = privLookup(TypeMetadata.class);
          // need to get the TypeMetadata.Entry class via reflection since it was deleted by JDK 17
          Class<?> entryClass = Class.forName("com.sun.tools.javac.code.TypeMetadata$Entry");
          MethodType mt =
              MethodType.methodType(
                  void.class, // constructor
                  entryClass);
          return lookup.findConstructor(TypeMetadata.class, mt);
        } catch (NoSuchMethodException | IllegalAccessException | ClassNotFoundException ex) {
          throw new RuntimeException(ex);
        }
      }
    }

    private static MethodHandle createGetMetadataHandleV17() {
      try {
        MethodHandles.Lookup lookup = privLookup(Type.class);
        MethodType mt = MethodType.methodType(TypeMetadata.class);
        return lookup.findVirtual(Type.class, "getMetadata", mt);
      } catch (NoSuchMethodException | IllegalAccessException e) {
        throw new RuntimeException(e);
      }
    }

    private static MethodHandle createClassTypeCtorHandleV17() {
      try {
        MethodHandles.Lookup lookup = privLookup(Type.ClassType.class);
        MethodType mt =
            MethodType.methodType(
                void.class,
                Type.class,
                com.sun.tools.javac.util.List.class,
                Symbol.TypeSymbol.class,
                TypeMetadata.class);
        return lookup.findConstructor(Type.ClassType.class, mt);
      } catch (NoSuchMethodException | IllegalAccessException e) {
        throw new RuntimeException(e);
      }
    }

    private static MethodHandle createArrayTypeCtorHandleV17() {
      try {
        MethodHandles.Lookup lookup = privLookup(Type.ArrayType.class);
        MethodType mt =
            MethodType.methodType(
                void.class, Type.class, Symbol.TypeSymbol.class, TypeMetadata.class);
        return lookup.findConstructor(Type.ArrayType.class, mt);
      } catch (NoSuchMethodException | IllegalAccessException e) {
        throw new RuntimeException(e);
      }
    }

    private static MethodHandle createWildcardTypeCtorHandleV17() {
      try {
        MethodHandles.Lookup lookup = privLookup(Type.WildcardType.class);
        MethodType mt =
            MethodType.methodType(
                void.class,
                Type.class,
                BoundKind.class,
                Symbol.TypeSymbol.class,
                TypeMetadata.class);
        return lookup.findConstructor(Type.WildcardType.class, mt);
      } catch (NoSuchMethodException | IllegalAccessException e) {
        throw new RuntimeException(e);
      }
    }

    /**
     * Used to get a MethodHandle for a virtual method from the specified class
     *
     * @param retTypeClass Class to indicate the return type of the desired method
     * @param paramTypeClass Class to indicate the parameter type of the desired method
     * @param refClass Class within which the desired method is contained
     * @param methodName Name of the desired method
     * @return The appropriate MethodHandle for the virtual method
     */
    private static MethodHandle createVirtualMethodHandle(
        Class<?> retTypeClass, Class<?> paramTypeClass, Class<?> refClass, String methodName) {
      MethodHandles.Lookup lookup = privLookup(refClass);
      MethodType mt = MethodType.methodType(retTypeClass, paramTypeClass);
      try {
        return lookup.findVirtual(refClass, methodName, mt);
      } catch (NoSuchMethodException | IllegalAccessException e) {
        throw new RuntimeException(e);
      }
    }

    @Override
    public TypeMetadata create(com.sun.tools.javac.util.List<Attribute.TypeCompound> attrs) {
      try {
        TypeMetadata.Annotations annotations =
            (TypeMetadata.Annotations) annotationsCtorHandle.invoke(attrs);
        return (TypeMetadata) typeMetadataCtorHandle.invoke(annotations);
      } catch (Throwable e) {
        throw new RuntimeException(e);
      }
    }

    @Override
    public Type cloneTypeWithMetadata(Type typeToBeCloned, TypeMetadata metadata) {
      try {
        Type detachedType = detachMutableTypeForMetadata(this, typeToBeCloned);
        return (Type) cloneWithMetadataHandle.invoke(detachedType, metadata);
      } catch (Throwable e) {
        throw new RuntimeException(e);
      }
    }

    @Override
    public Type.ClassType createClassType(Type baseType, Type enclosingType, List<Type> typeArgs) {
      try {
        TypeMetadata metadata = (TypeMetadata) getMetadataHandleV17.invoke(baseType);
        return (Type.ClassType)
            classTypeCtorHandleV17.invoke(
                enclosingType,
                com.sun.tools.javac.util.List.from(typeArgs),
                baseType.tsym,
                metadata);
      } catch (Throwable e) {
        throw new RuntimeException(e);
      }
    }

    @Override
    public Type.ArrayType createArrayType(Type.ArrayType baseType, Type elementType) {
      try {
        TypeMetadata metadata = (TypeMetadata) getMetadataHandleV17.invoke(baseType);
        return (Type.ArrayType) arrayTypeCtorHandleV17.invoke(elementType, baseType.tsym, metadata);
      } catch (Throwable e) {
        throw new RuntimeException(e);
      }
    }

    @Override
    public Type.WildcardType createWildcardType(Type.WildcardType baseType, Type boundType) {
      try {
        TypeMetadata metadata = (TypeMetadata) getMetadataHandleV17.invoke(baseType);
        return (Type.WildcardType)
            wildcardTypeCtorHandleV17.invoke(boundType, baseType.kind, baseType.tsym, metadata);
      } catch (Throwable e) {
        throw new RuntimeException(e);
      }
    }

    @Override
    public Type.TypeVar createDetachedTypeVar(Type.TypeVar baseType, Type upperBound) {
      if (baseType instanceof Type.CapturedType capturedType) {
        return createDetachedCapturedType(capturedType, capturedType.wildcard, upperBound);
      }
      try {
        TypeMetadata metadata = (TypeMetadata) getMetadataHandleV17.invoke(baseType);
        Type.TypeVar detachedType = createDetachedTypeVarWithoutMetadata(baseType, upperBound);
        return (Type.TypeVar) cloneWithMetadataHandle.invoke(detachedType, metadata);
      } catch (Throwable e) {
        throw new RuntimeException(e);
      }
    }

    @Override
    public Type.CapturedType createDetachedCapturedType(
        Type.CapturedType baseType, Type.WildcardType wildcard, Type upperBound) {
      try {
        TypeMetadata metadata = (TypeMetadata) getMetadataHandleV17.invoke(baseType);
        Type.CapturedType detachedType =
            createDetachedCapturedTypeWithoutMetadata(baseType, wildcard, upperBound);
        return (Type.CapturedType) cloneWithMetadataHandle.invoke(detachedType, metadata);
      } catch (Throwable e) {
        throw new RuntimeException(e);
      }
    }
  }

  /**
   * Provides implementations for methods under TypeMetadataBuilder compatible with the updates made
   * to the library methods for JDK 21+. Calls the APIs directly since we compile on a recent JDK.
   */
  class JDK21TypeMetadataBuilder implements TypeMetadataBuilder {

    @Override
    public TypeMetadata create(com.sun.tools.javac.util.List<Attribute.TypeCompound> attrs) {
      ListBuffer<Attribute.TypeCompound> b = new ListBuffer<>();
      b.appendList(attrs);
      return new TypeMetadata.Annotations(b);
    }

    /** In JDK 21+ cloneWithMetadata was removed; use dropMetadata/addMetadata. */
    @Override
    public Type cloneTypeWithMetadata(Type typeToBeCloned, TypeMetadata metadata) {
      Type detachedType = detachMutableTypeForMetadata(this, typeToBeCloned);
      Type without = detachedType.dropMetadata(metadata.getClass());
      return without.addMetadata(metadata);
    }

    @Override
    public Type.ClassType createClassType(Type baseType, Type enclosingType, List<Type> typeArgs) {
      com.sun.tools.javac.util.List<TypeMetadata> metadata = baseType.getMetadata();
      return new Type.ClassType(
          enclosingType, com.sun.tools.javac.util.List.from(typeArgs), baseType.tsym, metadata);
    }

    @Override
    public Type.ArrayType createArrayType(Type.ArrayType baseType, Type elementType) {
      com.sun.tools.javac.util.List<TypeMetadata> metadata = baseType.getMetadata();
      return new Type.ArrayType(elementType, baseType.tsym, metadata);
    }

    @Override
    public Type.WildcardType createWildcardType(Type.WildcardType baseType, Type boundType) {
      com.sun.tools.javac.util.List<TypeMetadata> metadata = baseType.getMetadata();
      return new Type.WildcardType(boundType, baseType.kind, baseType.tsym, metadata);
    }

    @Override
    public Type.TypeVar createDetachedTypeVar(Type.TypeVar baseType, Type upperBound) {
      if (baseType instanceof Type.CapturedType capturedType) {
        return createDetachedCapturedType(capturedType, capturedType.wildcard, upperBound);
      }
      return copyMetadata(createDetachedTypeVarWithoutMetadata(baseType, upperBound), baseType);
    }

    @Override
    public Type.CapturedType createDetachedCapturedType(
        Type.CapturedType baseType, Type.WildcardType wildcard, Type upperBound) {
      return (Type.CapturedType)
          copyMetadata(
              createDetachedCapturedTypeWithoutMetadata(baseType, wildcard, upperBound), baseType);
    }

    /** Copies all metadata from {@code baseType} to the initially metadata-free {@code newType}. */
    private static Type.TypeVar copyMetadata(Type.TypeVar newType, Type.TypeVar baseType) {
      Type.TypeVar result = newType;
      // addMetadata prepends, so iterate backwards to preserve javac's metadata ordering.
      for (TypeMetadata metadata : baseType.getMetadata().reverse()) {
        result = (Type.TypeVar) result.addMetadata(metadata);
      }
      return result;
    }
  }
}
