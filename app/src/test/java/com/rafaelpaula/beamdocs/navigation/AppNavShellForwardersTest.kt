package com.rafaelpaula.beamdocs.navigation

import java.lang.reflect.Constructor
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Proxy
import java.lang.reflect.Type
import java.lang.reflect.WildcardType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Test

/**
 * Every callback the shell hands the navigation graph goes through a forwarder to the shell's
 * latest lambda. The forwarders are written out by hand, so this walks every function-typed
 * property reflectively: a field added later - with or without a default - fails here until it has
 * its forwarder, instead of silently reaching destinations as its default.
 */
class AppNavShellForwardersTest {

    @Test
    fun everyChromeCallbackIsForwarded() {
        val calls = mutableListOf<Int>()
        val latest = recordingInstance(AppNavHostChrome::class.java, calls)
        val forwarded = latest.withCallbacks(chromeCallbackForwarders { latest })

        assertEveryCallbackForwarded(AppNavHostChrome::class.java, latest, forwarded, calls)
    }

    @Test
    fun everyNavHostCallbackIsForwarded() {
        val calls = mutableListOf<Int>()
        val latest = recordingInstance(AppNavHostCallbacks::class.java, calls)

        assertEveryCallbackForwarded(
            AppNavHostCallbacks::class.java,
            latest,
            forwardingNavHostCallbacks { latest },
            calls
        )
    }

    @Test
    fun everyPostScanCallbackIsForwarded() {
        val calls = mutableListOf<Int>()
        val latest = recordingInstance(PostScanReviewCallbacks::class.java, calls)

        assertEveryCallbackForwarded(
            PostScanReviewCallbacks::class.java,
            latest,
            forwardingPostScanReview { latest },
            calls
        )
    }

    @Test
    fun aForwarderCallsTheLatestLambdaNotTheFirst() {
        val first = recordingInstance(AppNavHostCallbacks::class.java, mutableListOf())
        val secondCalls = mutableListOf<Int>()
        val second = recordingInstance(AppNavHostCallbacks::class.java, secondCalls)
        var latest = first
        val forwarded = forwardingNavHostCallbacks { latest }

        latest = second
        forwarded.onWelcomeBack()

        assertEquals(1, secondCalls.size)
    }

    private fun <T : Any> assertEveryCallbackForwarded(
        type: Class<T>,
        latest: T,
        forwarded: T,
        calls: MutableList<Int>
    ) {
        val getters = functionGetters(type)
        check(getters.isNotEmpty()) { "${type.simpleName} has no callbacks to check" }
        getters.forEach { (getter, argumentTypes) ->
            val original = getter.invoke(latest)
            val forwarder = getter.invoke(forwarded)
            assertNotSame("${type.simpleName}.${getter.name} is passed through raw", original, forwarder)

            calls.clear()
            invokeFunction(forwarder, argumentTypes)
            assertEquals(
                "${type.simpleName}.${getter.name} does not reach the latest lambda",
                listOf(System.identityHashCode(original)),
                calls
            )
        }
    }

    /** Getters returning a Kotlin function type, with the function's argument types. */
    private fun functionGetters(type: Class<*>): List<Pair<Method, List<Type>>> =
        type.declaredMethods
            .filter { method ->
                method.parameterCount == 0 &&
                    method.name.startsWith("get") &&
                    !Modifier.isStatic(method.modifiers) &&
                    method.returnType.name.startsWith(FUNCTION_PREFIX)
            }
            .sortedBy { it.name }
            .map { method -> method to functionArgumentTypes(method.genericReturnType) }

    private fun functionArgumentTypes(type: Type): List<Type> =
        (type as ParameterizedType).actualTypeArguments.dropLast(1).map { argument ->
            if (argument is WildcardType) argument.lowerBounds.firstOrNull() ?: argument.upperBounds.first()
            else argument
        }

    private fun <T : Any> recordingInstance(type: Class<T>, calls: MutableList<Int>): T {
        @Suppress("UNCHECKED_CAST")
        val constructor = type.declaredConstructors.single { candidate ->
            candidate.parameterTypes.none { it.name == DEFAULT_MARKER }
        } as Constructor<T>
        constructor.isAccessible = true
        val arguments = constructor.parameterTypes.map { parameterType ->
            if (parameterType.name.startsWith(FUNCTION_PREFIX)) recordingFunction(parameterType, calls)
            else valueOf(parameterType)
        }
        return constructor.newInstance(*arguments.toTypedArray())
    }

    /** A function that records its own identity when called. */
    private fun recordingFunction(functionType: Class<*>, calls: MutableList<Int>): Any =
        Proxy.newProxyInstance(functionType.classLoader, arrayOf(functionType)) { proxy, method, args ->
            when (method.name) {
                "invoke" -> Unit.also { calls += System.identityHashCode(proxy) }
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args?.firstOrNull()
                "toString" -> "recording ${functionType.simpleName}"
                else -> null
            }
        }

    /** Calls [function] through its `FunctionN` interface, as compiled Kotlin does. */
    private fun invokeFunction(function: Any?, argumentTypes: List<Type>) {
        val arguments = argumentTypes.map { valueOf(it as Class<*>) }
        val functionInterface = Class.forName(FUNCTION_PREFIX + arguments.size)
        val invoke = functionInterface.getMethod("invoke", *Array(arguments.size) { Any::class.java })
        invoke.invoke(function, *arguments.toTypedArray())
    }

    /** A non-null value of [type]: forwarders are compiled with null checks on their parameters. */
    private fun valueOf(type: Class<*>): Any? = when {
        type == java.lang.Boolean.TYPE || type == java.lang.Boolean::class.java -> false
        type == Integer.TYPE || type == Integer::class.java -> 0
        type == java.lang.Long.TYPE || type == java.lang.Long::class.java -> 0L
        type == String::class.java -> ""
        type.isInterface -> Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, _, _ -> null }
        type.declaredMethods.any { it.name == BOX_METHOD } -> {
            val box = type.declaredMethods.single { it.name == BOX_METHOD }
            box.isAccessible = true
            box.invoke(null, valueOf(box.parameterTypes.single()))
        }
        // Only identity matters here, so a class with no usable constructor is allocated bare.
        else -> allocateInstance.invoke(unsafe, type)
    }

    private val unsafe: Any = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe")
        .apply { isAccessible = true }
        .get(null)
    private val allocateInstance: Method = unsafe.javaClass.getMethod("allocateInstance", Class::class.java)

    private companion object {
        const val FUNCTION_PREFIX = "kotlin.jvm.functions.Function"
        const val DEFAULT_MARKER = "kotlin.jvm.internal.DefaultConstructorMarker"
        const val BOX_METHOD = "box-impl"
    }
}
