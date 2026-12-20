package org.tbc.launcher;

/** Process snapshot for status. Tests use the factories; production wraps a {@link Process}. */
public interface ProcessProbe {
    boolean present();

    boolean alive();

    Integer exitCode();

    static ProcessProbe absent() {
        return Absent.INSTANCE;
    }

    static ProcessProbe running() {
        return Running.INSTANCE;
    }

    static ProcessProbe exited(int code) {
        return new Exited(code);
    }

    static ProcessProbe of(Process process) {
        if (process == null) {
            return absent();
        }
        return new Live(process);
    }

    enum Absent implements ProcessProbe {
        INSTANCE;

        @Override
        public boolean present() {
            return false;
        }

        @Override
        public boolean alive() {
            return false;
        }

        @Override
        public Integer exitCode() {
            return null;
        }
    }

    enum Running implements ProcessProbe {
        INSTANCE;

        @Override
        public boolean present() {
            return true;
        }

        @Override
        public boolean alive() {
            return true;
        }

        @Override
        public Integer exitCode() {
            return null;
        }
    }

    record Exited(int code) implements ProcessProbe {
        @Override
        public boolean present() {
            return true;
        }

        @Override
        public boolean alive() {
            return false;
        }

        @Override
        public Integer exitCode() {
            return code;
        }
    }

    final class Live implements ProcessProbe {
        private final Process process;

        Live(Process process) {
            this.process = process;
        }

        @Override
        public boolean present() {
            return true;
        }

        @Override
        public boolean alive() {
            return process.isAlive();
        }

        @Override
        public Integer exitCode() {
            if (process.isAlive()) {
                return null;
            }
            return process.exitValue();
        }
    }
}
