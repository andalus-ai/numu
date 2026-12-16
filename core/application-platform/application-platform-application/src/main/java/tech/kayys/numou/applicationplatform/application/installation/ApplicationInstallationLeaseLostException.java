package tech.kayys.numou.applicationplatform.application.installation;

/** Signals that a worker attempted a lifecycle write after losing its outbox lease. */
public final class ApplicationInstallationLeaseLostException extends RuntimeException {
    public ApplicationInstallationLeaseLostException() {
        super("Installation outbox lease is no longer owned by this worker");
    }
}
