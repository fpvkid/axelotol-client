package axelotol.cmd;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(java.lang.annotation.ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface CommandRegister {

    String name();

    String description() default "";

    String[] aliases() default {};

    CommandCategory category() default CommandCategory.MISC;

    String[] usage() default {};

    String[] examples() default {};
    int key() default 0;
}
