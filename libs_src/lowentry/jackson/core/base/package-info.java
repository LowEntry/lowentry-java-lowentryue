/**
 * Base classes used by concrete Parser and Generator implementations;
 * contain functionality that is not specific to JSON or input
 * abstraction (byte vs char).
 * Most formats extend these types, although it is also possible to
 * directly extend {@link lowentry.jackson.core.JsonParser} or
 * {@link lowentry.jackson.core.JsonGenerator}.
 */
package lowentry.jackson.core.base;
