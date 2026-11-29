package axelotol.modules.module;

import axelotol.modules.module.category.ModuleCategory;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface FunctionRegister {
    String name();
    ModuleCategory category();
    String description();
    boolean enabledByDefault() default false;
    boolean extendedAccess() default false;
    int key() default 0;
}
