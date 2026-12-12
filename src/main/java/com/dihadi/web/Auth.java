package com.dihadi.web;

final class Auth {

    private Auth() { }

    /** Rejects requests where the acting profile does not own the resource. */
    static void same(String resourceOwner, String actor) {
        if (actor == null || !actor.equalsIgnoreCase(resourceOwner)) {
            throw ApiException.forbidden("You can only act as yourself");
        }
    }
}
