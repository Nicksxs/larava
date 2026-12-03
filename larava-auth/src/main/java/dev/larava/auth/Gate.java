package dev.larava.auth;

import dev.larava.http.HttpException;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;

/**
 * Laravel-style Gate for fine-grained RBAC and resource ownership authorization.
 */
public final class Gate {

    private final Map<String, BiPredicate<Authenticatable, Object>> abilities = new ConcurrentHashMap<>();

    public Gate define(String ability, BiPredicate<Authenticatable, Object> policy) {
        abilities.put(ability, policy);
        return this;
    }

    public boolean allows(Authenticatable user, String ability, Object resource) {
        if (user == null) {
            return false;
        }
        BiPredicate<Authenticatable, Object> policy = abilities.get(ability);
        return policy != null && policy.test(user, resource);
    }

    public boolean denies(Authenticatable user, String ability, Object resource) {
        return !allows(user, ability, resource);
    }

    public void authorize(Authenticatable user, String ability, Object resource) {
        if (denies(user, ability, resource)) {
            throw HttpException.forbidden("This action is unauthorized: " + ability);
        }
    }
}
