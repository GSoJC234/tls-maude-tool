TLSProfiles:
  tester:
    CACertificatePath: "/certs/ca-cert.pem"
    TestRole: Tester
    applicationDataCount: 1
    TLSRole: Server
    CertificatePath: "/certs/server-rsa-cert.pem"
    PrivateKeyPath: "/certs/server-rsa-key.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_RSA_WITH_AES_128_CBC_SHA]
    Compressions: [null]
    ServerApplicationData: bytes(0x0000000000000000000000)
  target:
    CertificatePath: "/certs/client-rsa-cert.pem"
    PrivateKeyPath: "/certs/client-rsa-key.pem"
    TestRole: Target
    applicationDataCount: 1
    TLSRole: Client
    LibraryName: "tlslite-ng"
    LibraryVersion: "0.7.3"
    LibraryPath: "/opt/tlslite-ng-venv/bin/tls.py"
    CACertificatePath: "/certs/ca-cert.pem"
    CACertificateType: rsa
    CertificateType: rsa
    PrivateKeyType: rsa
    CertificateSignatureAlgorithm: {rsa,sha256}
    Version: TLS12
    CipherSuites: [TLS_RSA_WITH_AES_128_CBC_SHA]
    Compressions: [null]
