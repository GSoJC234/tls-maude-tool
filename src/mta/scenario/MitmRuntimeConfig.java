package mta.scenario;

/** Connection endpoints and local identity for a two-leg MITM scenario. */
public record MitmRuntimeConfig(
        String listenIp,
        int listenPort,
        String serverIp,
        int serverPort,
        String certificatePath,
        String privateKeyPath) {

    public MitmRuntimeConfig {
        requireText(listenIp, "MITM Ip");
        requirePort(listenPort, "MITM Port");
        requireText(serverIp, "MITM ConnectionIp");
        requirePort(serverPort, "MITM ConnectionPort");
        requireText(certificatePath, "MITM CertificatePath");
        requireText(privateKeyPath, "MITM PrivateKeyPath");
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
    }

    private static void requirePort(int value, String field) {
        if (value < 1 || value > 65535) {
            throw new IllegalArgumentException(field + " must be between 1 and 65535");
        }
    }
}
