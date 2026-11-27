package br.edu.ucsal.as.scea.shared.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guard of IDA-03 (RNF010): every route of every controller declares which profile may call it,
 * so a new endpoint is never open to any logged-in account by accident.
 *
 * <p>The rule is {@code @PreAuthorize} with {@link AccessProfiles}, on the class or on each handler
 * method. The only routes without profile are listed in {@link #PUBLIC_ROUTES}.
 */
class ControllerAuthorizationTest {

    private static final String BASE_PACKAGE = "br.edu.ucsal.as.scea";

    /**
     * Login (IDA-02) and password definition by the e-mail link (IDA-07): called before there is a
     * token. Listed by method, so the other routes of the same controller (logout, IDA-04) are
     * still checked.
     */
    private static final Set<String> PUBLIC_ROUTES = Set.of("AuthController.login", "AuthController.definePassword",
            "AuthController.forgotPassword");

    @Test
    void everyRouteDeclaresTheAllowedProfile() throws Exception {
        List<String> unprotected = new ArrayList<>();
        for (Class<?> controller : controllers()) {
            if (AnnotatedElementUtils.hasAnnotation(controller, PreAuthorize.class)) {
                continue;
            }
            Arrays.stream(controller.getDeclaredMethods())
                    .filter(method -> AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class))
                    .filter(method -> !AnnotatedElementUtils.hasAnnotation(method, PreAuthorize.class))
                    .map(method -> controller.getSimpleName() + "." + method.getName())
                    .filter(route -> !PUBLIC_ROUTES.contains(route))
                    .forEach(unprotected::add);
        }

        assertThat(unprotected)
                .as("Routes without @PreAuthorize(AccessProfiles.X): declare who may call them (IDA-03)")
                .isEmpty();
    }

    @Test
    void theScanFindsTheControllers() throws Exception {
        // Guards the guard: an empty scan would make the test above pass without checking anything.
        assertThat(controllers()).extracting(Class::getSimpleName)
                .contains("AuditLogController");
    }

    /** Controllers of the application; classes nested in tests (test doubles) are skipped. */
    private static List<Class<?>> controllers() throws ClassNotFoundException {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<Class<?>> found = new ArrayList<>();
        for (BeanDefinition definition : scanner.findCandidateComponents(BASE_PACKAGE)) {
            Class<?> type = Class.forName(definition.getBeanClassName());
            if (type.getEnclosingClass() == null) {
                found.add(type);
            }
        }
        return found;
    }
}
