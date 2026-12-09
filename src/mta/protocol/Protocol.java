package mta.protocol;


import mta.maude.constant.*;

public interface Protocol {
    void accept(String alias, String ip, int port);
    void connect(String alias, String ip, int port);
    void close(String alias);
    Variable recv(String alias);
    void send(String alias, Variable msg);
    void checkConnection(String alias);
    void changeProtocolVersion(String alias, Variable version);
    Variable encrypt(String alias, Variable message);
    /** Encrypt a record using the exact TLS 1.3 inner plaintext supplied by a byte reference. */
    Variable encrypt(String alias, Variable message, Variable tls13InnerPlaintext);
    Variable encrypt(Variable message, Variable key);
    Variable decrypt(String alias, Variable message);
    Variable decrypt(Variable message, Variable key);
    void assertEqual(Variable var1, Variable var2);

    Variable constant(int number);
    Variable constant(boolean value);
    Variable constant(ProtocolMessageType msgType);
    Variable constant(ProtocolVersion version);
    Variable constant(HandshakeMessageType msgType);
    Variable constant(CipherSuite... ciphers);
    Variable constant(CompressionMethod... methods);
    Variable constant(AlertLevel level);
    Variable constant(CurveType curveType);
    Variable constant(MessageSize size);
    Variable constant(NamedGroup... groups);
    Variable constant(ECPointFormat... formats);
    Variable constant(SignatureAlgorithm... signatureAlgorithms);
    Variable constant(AlertDescription description);
    Variable constant(SupportedVersion... supportedVersions);
    Variable constant(PskKeyExchangeMode... pskKeyExchangeModes);
    Variable constant(CertificateType... certificateType);
    Variable constant(OidFilterSpec... filters);
    Variable constant(OcspResponseSpec... responses);
    Variable constant(PaddingPattern pattern);
    Variable constant(ClientKeyExchangeField field);
    /** Supplies an exact byte sequence without depending on TLS-Attacker defaults. */
    Variable bytes(int... values);
    /** Supplies an exact byte sequence from an even-length 0x hexadecimal literal. */
    Variable bytesFromHex(String literal);
    /** Generates a random SessionID payload of the requested byte length. */
    Variable sessionId(int size);
    /** Generates a random SessionID payload using 32 bytes as the size-category baseline. */
    Variable sessionId(mta.maude.constant.MessageSize size);
    /** Supplies the exact SessionID length-field value to encode on the wire. */
    Variable sessionIdSize(int size);

    Variable getCertificate(String path);
    Variable genCertificatePrivateKey(String privateKeyPath);
    Variable generateRandom(Random random);
    /** Generates a 48-byte TLS RSA premaster secret; ZERO_NONCE requests 48 zero bytes. */
    Variable generatePreMasterSecret(Variable protocolVersion, Random nonce);
    /** Uses the already materialized value of a model nonce term. */
    Variable generatePreMasterSecret(Variable protocolVersion, Variable nonce);
    Variable earlyDataPayload();
    /** Generates a NewSessionTicket with the 32-byte default identity size. */
    Variable generateTicket(Variable nonce);
    Variable generateTicket(Variable ticketSize, Variable nonce);
    Variable generatePSK(String alias, Variable ticket);
    void setTicketAgeMillis(String alias, Variable ticket, Variable ageMillis);
    Variable generateEmptyCertificate();

    Variable getContentType(Variable msg);
    Variable getRecordVersion(Variable msg);
    Variable getProtocolVersion(Variable msg);
    Variable getHandshakeMessageType(Variable msg);
    Variable getCipherSuite(Variable msg, int idx);
    Variable getRandom(Variable msg);
    Variable getSessionId(Variable msg);
    Variable getCompressionMethod(Variable msg, int idx);
    Variable getAlertLevel(Variable msg);
    Variable getAlertDescription(Variable msg);
    /** Returns whether an EncryptedExtensions message accepts TLS 1.3 early data. */
    Variable getEarlyDataAccepted(Variable msg);
    Variable getSupportedVersion(Variable msg, int idx);
    Variable getAuthenticationAlgorithm(Variable msg, int idx);
    Variable getNamedGroup(Variable msg, int idx);
    Variable getKeyShareEntry(Variable msg, int idx);
    Variable getPskExchangeMode(Variable msg, int idx);
    Variable getPublicKeyFromKeyShare(Variable msg);
    Variable getKeyShareNamedGroup(Variable keyShares);
    Variable getHandshakeBody(Variable msg);
    Variable getCertificate(Variable msg);
    Variable getPublicKeyFromCertificate(Variable msg);
    Variable getRSAPreMasterSecret(String alias, Variable msg);
    Variable getTicket(Variable msg);
    Variable getCertificateContext(Variable msg);


    Variable calculateMasterSecret(String clientAlias, String serverAlias, Variable preMasterSecret, Variable clientRandom, Variable serverRandom);


    Variable buildRecord(String alias, Variable content_type, Variable record_version, Variable record_len, Variable... messages);
    /** Splits a serialized plaintext handshake record at a fragment-byte offset. */
    Variable splitHandshakeRecord(String alias, Variable record, int splitOffset);
    /** Splits a serialized plaintext handshake record into records no larger than the payload limit. */
    Variable fragmentHandshakeRecord(String alias, Variable record, int maxFragmentLength);
    Variable buildClientHello_old(String alias, Variable handshake_type, Variable versions, Variable ciphers_len, Variable ciphers, Variable random, Variable sessionIdLen, Variable sessionId, Variable compression_len, Variable methods);
    Variable buildClientHello(String alias, Variable handshake_type, Variable versions, Variable ciphers_len, Variable ciphers, Variable random, Variable sessionId, Variable sessionIdSize, Variable compression_len, Variable methods);
    Variable buildServerHello(String alias, Variable handshake_type, Variable version, Variable suite, Variable random, Variable session_len, Variable sessionId, Variable compression);
    /**
     * Legacy ECDHE ServerKeyExchange builder. New scenarios should explicitly provide the
     * signature algorithm so that the wire field and the generated signature stay consistent.
     */
    @Deprecated
    Variable buildECDHEServerKeyExchange(String alias, Variable handshake_type, Variable curve_type,
            Variable named_curve, Variable ec_private, Variable signature_key);
    /** Builds ECDHE ServerKeyExchange using the requested TLS 1.2 signature scheme. */
    Variable buildECDHEServerKeyExchange(String alias, Variable handshake_type,
            Variable curve_type, Variable named_curve, Variable ec_private,
            Variable signature_key, Variable signature_algorithm);
    /**
     * Compatibility alias for scenarios created before the explicit-algorithm overload became
     * canonical.
     */
    @Deprecated
    Variable buildECDHEServerKeyExchangeWithSignature(String alias, Variable handshake_type,
            Variable curve_type, Variable named_curve, Variable ec_private,
            Variable signature_key, Variable signature_algorithm);
    Variable buildServerHelloDone(String alias, Variable handshake_type);
    Variable buildECDHClientKeyExchange(String alias, Variable handshake_type, Variable ec_private);
    Variable buildClientKeyExchange(String alias, Variable handshake_type, Variable public_key,
                                    Variable pre_master_secret);
    /** Replaces the RSA ciphertext on the wire, leaving the local premaster secret unchanged. */
    Variable buildClientKeyExchange(String alias, Variable handshake_type, Variable public_key,
                                    Variable pre_master_secret, Variable encrypted_pre_master_secret);
    /** Uses an External PSK key and a wire PSK identity for RSA-PSK.
     * Also accepts the earlier (ClientKeyExchangeField, value) form for compatibility. */
    Variable buildClientKeyExchange(String alias, Variable handshake_type, Variable public_key,
                                    Variable pre_master_secret, Variable psk_key_or_field,
                                    Variable psk_identity_or_value);


    Variable buildCertificate(String alias, Variable handshake_type, Variable certificate_len, Variable certificate);
    Variable buildCertificate(String alias, Variable handshake_type, Variable certificate_len, Variable certificate, Variable certificate_request_context_len, Variable certificate_request_context);
    void addCertificateEntryStatusRequestExtension(String alias, Variable certificate_message,
                                                   int certificate_entry_index, Variable ocsp_response);
    Variable buildEncryptedExtension(String alias);
    Variable buildEncryptedExtension(String alias, Variable handshake_type);
    Variable buildCertificateRequest(String alias, Variable handshake_type, Variable certificate_type, Variable certificate_type_length, Variable certificate_algo, Variable certificate_algo_length);
    Variable buildCertificateRequest(String alias, Variable handshake_type, Variable certificate_context_len, Variable certificate_context);
    Variable buildCertificateVerify(String alias, Variable handshake_type, Variable certificate_private_key);
    Variable buildCertificateVerify(String alias, Variable handshake_type, Variable signatureHashAlgorithm, Variable certificate_private_key);
    Variable buildCertificateVerify(String alias, Variable handshake_type, Variable wireSignatureHashAlgorithm, Variable signingSignatureHashAlgorithm, Variable certificate_private_key);
    Variable buildChangeCipherSpec(String alias);
    Variable buildChangeCipherSpec(String alias, boolean ccsProtocolTypeValid);
    Variable buildChangeCipherSpec(String alias, Variable ccsProtocolTypeValid);
    /** Keeps the declared heartbeat payload length independent of the actual payload bytes. */
    Variable buildHeartbeat(String alias, Variable heartbeatType, Variable declaredPayloadLength);
    Variable buildHeartbeat(String alias, Variable heartbeatType, Variable declaredPayloadLength,
                            Variable payload, Variable padding);
    Variable buildApplicationData(String alias, Variable payload);
    Variable buildEarlyData(String alias, Variable payload);
    Variable buildFinished(String alias, Variable handshake_type);
    Variable buildFinished(String alias, Variable handshake_type, Variable verify_data);
    Variable buildAlert(String alias, Variable level, Variable description);
    Variable buildNewSessionTicket(String alias, Variable ticket);

    void addSupportedSignatureAlgorithmExtension(String alias, Variable handshake_message, Variable supported_signature_algorithms);
    void addNamedCurvesExtension(String alias, Variable handshake_message, Variable named_curves);
    void addSupportedVersionExtension(String alias, Variable extension_len, Variable handshake_message, Variable supported_versions);
    void addSignatureAlgorithmExtension(String alias, Variable extension_len, Variable handshake_message, Variable algorithms);
    void addOidFiltersExtension(String alias, Variable extension_len, Variable handshake_message,
                                Variable filters);
    void addSignatureAlgorithmCertExtension(String alias, Variable extension_len, Variable handshake_message, Variable algorithms);
    void addSupportedGroupExtension(String alias, Variable extension_len, Variable handshake_message, Variable supported_groups);
    /** Adds the TLS EC Point Formats extension from raw bytes or typed point-format constants. */
    void addECPointFormatsExtension(String alias, Variable extension_len,
            Variable handshake_message, Variable point_formats);
    /** Adds a standards-encoded TLS server_name extension for the supplied DNS hostname. */
    void addServerNameIndicationExtension(String alias, Variable extension_len,
            Variable handshake_message, String hostname);
    void addPSKExchangeModeExtension(String alias, Variable extension_len, Variable handshake_message, Variable psk_exchange_modes);
    void addCHPreSharedKeyExtension(String alias, Variable extension_len, Variable handshake_message, Variable ticket);
    void setCHPreSharedKeyBinder(String alias, Variable handshake_message, Variable binder);
    void addSHPreSharedKeyExtension(String alias, Variable extension_len, Variable handshake_message, Variable ticket);
    void addPostHandshakeAuthExtension(String alias, Variable extension_len, Variable handshake_message);
    void addRenegotiationInfoExtension(String alias, Variable extension_len, Variable handshake_message);
    void addCKSExtension(String alias, Variable extension_len, Variable handshake_message);
    void addClientCertificateTypeExtension(String alias, Variable extension_len,
            Variable handshake_message, Variable certificate_type);
    void addServerCertificateTypeExtension(String alias, Variable extension_len,
            Variable handshake_message, Variable certificate_type);
    /** Adds an empty TLS 1.2 session_ticket acknowledgment. */
    void addSessionTicketExtension(String alias, Variable extension_len, Variable handshake_message);
    /** Adds the fixed-type ECH extension with caller-supplied body bytes. */
    void addECHExtension(String alias, Variable extension_len, Variable handshake_message,
                         Variable extension_data);
    /** Adds one ECH retry extension to EncryptedExtensions from its body bytes. */
    void buildRetryConfigExtension(String alias, Variable extension_len,
                                   Variable handshake_message, Variable retry_configs);
    void addPaddingExtension(String alias, Variable padding_length, Variable padding_pattern,
                             Variable handshake_message);
    void addHeartbeatExtension(String alias, Variable heartbeatMode, Variable handshakeMessage);


    Variable buildEmptyKeyShareEntryList();
    void addKeyShareEntry(String alias, Variable entry_list, Variable nonce, Variable named_group);
    /** Uses exact key_exchange bytes while preserving the private key in the workflow context. */
    void addKeyShareEntry(String alias, Variable entry_list, Variable nonce, Variable named_group,
                          Variable public_key);
    void addEarlyDataExtension(String alias, Variable extension_len, Variable handshake_message);
    void addPostHandshakeExtension(String alias, Variable extension_len, Variable handshake_message);
    void addKeyShareExtension(String alias, Variable extension_len, Variable handshake_message, Variable key_share_entry_list);
    void addHRRKeyShareExtension(String alias, Variable extension_len, Variable handshake_message, Variable named_group);
    void addExtensionLen(String alias, Variable extension_len, Variable handshake_message);
    void addHandshakeLen(String alias, Variable handshake_len, Variable handshake_message);


    Variable calculateMessageDigest(Variable... messages);
    Variable buildInvalidPaddingRSAClientKeyExchange(Variable publicKey, Variable serverRandom, Variable clientRandom, Variable nonce, String alias);

    Variable changeCertificate(Variable variable, Variable after_certificate, String alias);
    Variable changeVerifyData(Variable message, Variable masterSecret, String alias);
    Variable reEncryptRSAClientKeyExchange(Variable msg, Variable decrypt_key, Variable encrypt_key, String alias);
    Variable generateVerifyData(String alias);

    void setRandomPrivateKey(String group);
    void setCertificateEcPrivateKey(String keyPath, String namedCurve);

    void updateContext(String alias, Variable msg, boolean isSent);
    void setUpPSK(String alias, Variable psk);

}
