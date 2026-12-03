package io.github.robertomike.jakidate.utils

import jakarta.validation.ConstraintValidatorContext
import java.lang.reflect.Field
import java.lang.reflect.Method

/**
 * Utility class for working with constraint validation messages.
 *
 * This class provides methods for building and customizing constraint validation messages.
 *
 * @author Roberto Micheletti
 * @since 1.0.0
 */
class MessageUtil(private val context: ConstraintValidatorContext) {
    /**
     * The base template for constraint validation messages.
     */
    var baseTemplate = "jakidate"
    /**
     * The function used to add message parameters to the constraint validation context.
     */
    private var addParameterMethod: Method? = null

    /**
     * Resets the default constraint validation message.
     *
     * This method disables the default constraint validation message.
     */
    fun resetDefaultMessage() {
        context.disableDefaultConstraintViolation()
    }

    /**
     * Changes the constraint validation messages to the specified messages.
     *
     * This method resets the default constraint validation message and adds the specified messages.
     *
     * @param messages the messages to be added
     */
    fun changeMessages(vararg messages: String) {
        resetDefaultMessage()
        messages.forEach(this::addMessage)
    }

    /**
     * Adds a constraint validation message with the specified parameters.
     *
     * This method adds a constraint validation message with the specified parameters to the context.
     *
     * @param message the message to be added
     * @param parameters the parameters for the message
     */
    fun addMessage(message: String, vararg parameters: Pair<String, Any>) {
        addParameters(*parameters)
        val template = templateMessage(message)
        template.addConstraintViolation()
    }

    /**
     * Adds parameters to the constraint validation context.
     *
     * This method adds the specified parameters to the constraint validation context.
     *
     * @param parameters the parameters to be added
     */
    fun addParameters(vararg parameters: Pair<String, Any>) {
        if (parameters.isEmpty()) return
        val method = addParameterMethod ?: findAddParameterMethod(context.javaClass)?.also { addParameterMethod = it }

        method?.let {
            parameters.forEach { method.invoke(context, it.first, it.second) }
        }
    }

    private companion object {
        /**
         * Finds `addMessageParameter(String, Object)` (Hibernate Validator's context) by its exact signature.
         *
         * Hibernate Validator 9.1.6 added an overload with a third argument, so matching by name alone can pick the
         * wrong one ("Callable expects 4 arguments, but 3 were provided"). A context without the method (another
         * provider) gets no parameters, as before.
         *
         * The method is taken from an interface first (`HibernateConstraintValidatorContext`, exported): the
         * implementing class lives in a package Hibernate Validator does not export, so on the module path invoking
         * the method found on it throws `IllegalAccessException`. The class itself is the fallback, for a context
         * that declares the method without an interface.
         */
        fun findAddParameterMethod(type: Class<*>): Method? =
            interfacesOf(type).firstNotNullOfOrNull { lookup(it) } ?: lookup(type)

        private fun lookup(type: Class<*>): Method? = try {
            type.getMethod("addMessageParameter", String::class.java, Any::class.java)
        } catch (_: NoSuchMethodException) {
            null
        }

        private fun interfacesOf(type: Class<*>): Sequence<Class<*>> {
            val seen = LinkedHashSet<Class<*>>()
            fun visit(iface: Class<*>) {
                if (seen.add(iface)) iface.interfaces.forEach(::visit)
            }
            generateSequence(type) { it.superclass }.forEach { c -> c.interfaces.forEach(::visit) }
            return seen.asSequence()
        }
    }

    /**
     * Adds a constraint validation message for the specified property with the specified parameters.
     *
     * This method adds a constraint validation message for the specified property with the specified parameters to the context.
     *
     * @param property the property for which the message is being added
     * @param message the message to be added
     * @param parameters the parameters for the message
     */
    fun addMessageForProperty(property: String, message: String, vararg parameters: Pair<String, Any>) {
        addParameters(*parameters)
        templateMessage(message)
            .addPropertyNode(property)
            .addConstraintViolation()
    }

    /**
     * Adds a constraint validation message for the specified property with the specified parameters.
     *
     * This method adds a constraint validation message for the specified property with the specified parameters to the context.
     *
     * @param property the property for which the message is being added
     * @param message the message to be added
     * @param parameters the parameters for the message
     */
    fun addMessageForProperty(property: Field, message: String, vararg parameters: Pair<String, Any>) {
        addMessageForProperty(property.name, message, *parameters)
    }

    /**
     * Builds a constraint validation message template with the specified message.
     *
     * This method builds a constraint validation message template with the specified message and returns a ConstraintViolationBuilder.
     *
     * @param message the message for which the template is being built
     * @return a ConstraintViolationBuilder
     */
    private fun templateMessage(message: String): ConstraintValidatorContext.ConstraintViolationBuilder {
        return context.buildConstraintViolationWithTemplate("{${baseTemplate}.${message}}")
    }
}