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

/** Contains error message string to be displayed and the message type from {@link MessageTypes}. */
public class ErrorMessage {
  MessageTypes messageType;
  String message;

  public ErrorMessage(MessageTypes messageType, String message) {
    this.messageType = messageType;
    this.message = message;
  }

  public enum MessageTypes {
    DEREFERENCE_NULLABLE,
    RETURN_NULLABLE,
    PASS_NULLABLE,
    ASSIGN_FIELD_NULLABLE,
    WRONG_OVERRIDE_RETURN,
    WRONG_OVERRIDE_PARAM,
    METHOD_NO_INIT,
    FIELD_NO_INIT,
    UNBOX_NULLABLE,
    NONNULL_FIELD_READ_BEFORE_INIT,
    NULLABLE_VARARGS_UNSUPPORTED,
    ANNOTATION_VALUE_INVALID,
    CAST_TO_NONNULL_ARG_NONNULL,
    GET_ON_EMPTY_OPTIONAL,
    SWITCH_EXPRESSION_NULLABLE,
    POSTCONDITION_NOT_SATISFIED,
    PRECONDITION_NOT_SATISFIED,
    WRONG_OVERRIDE_POSTCONDITION,
    WRONG_OVERRIDE_PRECONDITION,
    TYPE_PARAMETER_CANNOT_BE_NULLABLE,
    ASSIGN_GENERIC_NULLABLE,
    RETURN_NULLABLE_GENERIC,
    PASS_NULLABLE_GENERIC,
    WRONG_OVERRIDE_RETURN_GENERIC,
    WRONG_OVERRIDE_PARAM_GENERIC,
    ASSIGN_NULLABLE_TO_NONNULL_ARRAY,
    GENERIC_INFERENCE_FAILURE,
    NULLABLE_ON_WRONG_NESTED_CLASS_LEVEL,
    UNRECOGNIZED_NULLNESS_ANNOTATION_LOCATION
  }

  public String getMessage() {
    return message;
  }

  public MessageTypes getMessageType() {
    return messageType;
  }
}
