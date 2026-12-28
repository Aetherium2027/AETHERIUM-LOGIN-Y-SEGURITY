package io.aetherium.login.auth;

import de.mkammerer.argon2.Argon2;
import de.mkammerer.argon2.Argon2Factory;

public final class PasswordHasher {
    private final int iterations;
    private final int memoryKiB;
    private final int parallelism;

    public PasswordHasher(int iterations, int memoryKiB, int parallelism) {
        if (iterations < 2 || memoryKiB < 32768 || parallelism < 1)
            throw new IllegalArgumentException("Argon2id parameters are below safe minimums");
        this.iterations = iterations;
        this.memoryKiB = memoryKiB;
        this.parallelism = parallelism;
    }

    public String hash(char[] password) {
        Argon2 argon2 = Argon2Factory.create(Argon2Factory.Argon2Types.ARGON2id);
        try {
            return argon2.hash(iterations, memoryKiB, parallelism, password);
        } finally {
            argon2.wipeArray(password);
        }
    }

    public boolean verify(String encodedHash, char[] password) {
        Argon2 argon2 = Argon2Factory.create(Argon2Factory.Argon2Types.ARGON2id);
        try {
            return argon2.verify(encodedHash, password);
        } finally {
            argon2.wipeArray(password);
        }
    }
}
