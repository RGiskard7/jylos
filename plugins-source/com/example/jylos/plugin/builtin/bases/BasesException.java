package com.example.jylos.plugin.builtin.bases;

/**
 * A base that cannot be read or evaluated: bad YAML, a formula that does not parse, a function
 * that does not exist. Its message is shown to the reader in place of the view.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
final class BasesException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    BasesException(String message) {
        super(message);
    }
}
