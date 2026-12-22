package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry_test.utils.GoldenConversionSnapshot;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every public instance method that a space's class reports through
 * getClass().getMethods() can be invoked by reflection from outside the
 * library, as scripting languages and bean tools call it. A public method
 * inherited from a package-private superclass is only invocable when the
 * compiler adds a public bridge to the concrete class.
 */
class ReflectiveAccessTests {
    /**
     * Every registered space and every parent variant.
     *
     * @return named spaces
     */
    static Stream<Named<ColorSpace>> spaces() {
        return GoldenConversionSnapshot.snapshotSpaces().stream()
            .map(space -> Named.of(space.displayName(), space));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("spaces")
    void publicMethodsAreInvocableByReflection(ColorSpace space) {
        List<String> refused = new ArrayList<>();

        for (Method method : space.getClass().getMethods()) {
            if (Modifier.isStatic(method.getModifiers()) || method.getDeclaringClass() == Object.class) {
                continue;
            }

            try {
                method.invoke(space, argumentsFor(method, space));
            } catch (IllegalAccessException e) {
                refused.add(method.getName() + " (declared in " + method.getDeclaringClass().getName() + ")");
            } catch (InvocationTargetException e) {
                // Reached the method: what it does with these arguments is not under test
            }
        }

        assertTrue(refused.isEmpty(), "not invocable by reflection: " + refused);
    }

    /**
     * Arguments of the right types: channel 0, true, a mid value, and a value
     * array with one entry per channel; null for any other type.
     *
     * @param method method to call
     * @param space space whose channel count sizes the arrays
     * @return arguments
     */
    private static Object[] argumentsFor(Method method, ColorSpace space) {
        Class<?>[] types = method.getParameterTypes();
        Object[] arguments = new Object[types.length];

        for (int i = 0; i < types.length; i++) {
            if (types[i] == int.class) {
                arguments[i] = 0;
            } else if (types[i] == boolean.class) {
                arguments[i] = true;
            } else if (types[i] == double.class) {
                arguments[i] = 0.5;
            } else if (types[i] == double[].class) {
                arguments[i] = new double[space.componentCount()];
            }
        }

        return arguments;
    }
}
