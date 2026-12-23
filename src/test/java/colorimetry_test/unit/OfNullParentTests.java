package colorimetry_test.unit;

import colorimetry.ColorSpace;
import colorimetry.registry.ColorSpaceRegistry;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Every parent factory rejects a null parent with IllegalArgumentException.
 * A parent factory is a public static method of a registered space's class
 * that takes the space's accepted parent type and returns that class; all
 * of them are tested, with no exception list.
 */
class OfNullParentTests {
    static Stream<Named<Method>> parentFactories() {
        List<Named<Method>> factories = new ArrayList<>();

        for (ColorSpace space : ColorSpaceRegistry.INSTANCE.getEntries()) {
            Class<? extends ColorSpace> parentType = space.acceptedParentType();

            if (parentType == null) {
                continue;
            }

            for (Method method : space.getClass().getMethods()) {
                if (isParentFactory(method, space.getClass(), parentType)) {
                    factories.add(Named.of(space.getClass().getSimpleName() + "." + method.getName() + "(" + parentType.getSimpleName() + ")", method));
                }
            }
        }

        return factories.stream();
    }

    @ParameterizedTest
    @MethodSource("parentFactories")
    void nullParentIsRejected(Method factory) {
        InvocationTargetException thrown = assertThrows(InvocationTargetException.class, () -> factory.invoke(null, (Object) null));

        assertEquals(IllegalArgumentException.class, thrown.getCause().getClass());
    }

    private static boolean isParentFactory(Method method, Class<?> spaceClass, Class<?> parentType) {
        boolean isStatic = Modifier.isStatic(method.getModifiers());
        boolean takesParent = method.getParameterCount() == 1 && method.getParameterTypes()[0] == parentType;

        return isStatic && takesParent && spaceClass.isAssignableFrom(method.getReturnType());
    }
}
