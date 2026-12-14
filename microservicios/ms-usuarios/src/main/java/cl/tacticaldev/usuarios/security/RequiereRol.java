package cl.tacticaldev.usuarios.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// Marca un endpoint como protegido. Sin roles: basta un token valido.
// Con roles: el rol del token debe estar en la lista.
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiereRol {
    String[] value() default {};
}
