grammar Scenario;

@header {
package mta.scenario.antlr;
}

program: statement* EOF;

statement
    : assignment SEMI
    | functionCall SEMI
    | '(' (assignment | functionCall) ')' SEMI
    ;

assignment
    : variable ':=' expr
    ;

functionCall
    : certificate_entry_status_request_call
    | hex_bytes_call
    | function_name '(' argumentList? ')'
    ;

hex_bytes_call:
    BYTES LPAREN HEX_BYTES_LITERAL RPAREN
    ;

certificate_entry_status_request_call
    : ADD_CERTIFICATE_ENTRY_STATUS_REQUEST_EXTENSION LPAREN TID COMMA variable COMMA NAT COMMA maude_constant_list RPAREN
    ;

argumentList
    : argument (',' argument)*
    ;

argument:
    byte_reference | maude_constant_list | TID | functionCall | variable | value | nonce | other_constant | session_id_constant | session_id_size_constant | STRING_LITERAL
    ;

byte_reference:
    (BYTE_REF | INVALID_BYTE_REF) LPAREN NAT RPAREN
    ;

variable:
    'v' '[' NAT ']'
    ;

value:
    NAT | 'true' | 'false'
    ;

nonce:
    realNonce='nonce' '(' TID ',' NAT ')'
    | realNonce='nonce' '(' '@@TID@@' ',' NAT ')'
    | noNonce='noNonce'
    | hrrNonce='hrrNonce'
    | zeroNonce=ZERO_NONCE
    ;

expr: functionCall | byte_reference;

function_name:
    'checkConnection' | 'connect' | 'accept'
    | 'assertEqual'
    | 'getContentType' | 'getRecordVersion' | 'getHandshakeMessageType' | 'getProtocolVersion' | 'getCipherSuite'
    | 'getCompressionMethod' | 'getSupportedVersion' | 'getAuthenticationAlgorithm'
    | 'getKeyShareEntry' | 'getKeyShareNamedGroup' | 'getNamedGroup' | 'getAlertDescription' | 'getEarlyDataAccepted' | 'getCertificateContext'
    | 'getCertificate' | 'getPublicKeyFromCertificate' | 'getRandom' | 'getSessionId' | 'getHandshakeBody' | 'getAlertLevel' | 'getPskExchangeMode' | 'getTicket'
    | 'getRSAPreMasterSecret' | 'calculateMasterSecret' | 'buildEmptyKeyShareEntryList' | 'addKeyShareEntry' | 'addKeyShareExtension' | 'addHRRKeyShareExtension'
    | 'addSupportedVersionExtension' | 'addSignatureAlgorithmExtension' | 'addSignatureAlgorithmCertExtension' | 'addSupportedGroupExtension' | 'addPSKExchangeModeExtension' | 'addCHPreSharedKeyExtension' | 'setCHPreSharedKeyBinder' | 'addSHPreSharedKeyExtension'
    | 'addExtensionLen' | 'addHandshakeLen' | 'addSupportedSignatureAlgorithmExtension' | 'addNamedCurvesExtension' | 'addPostHandshakeAuthExtension' | 'addEarlyDataExtension'
    | 'addPaddingExtension' | 'addECPointFormatsExtension' | 'addServerNameIndicationExtension' | ADD_HEARTBEAT_EXTENSION
    | 'updateContext' | 'send' | 'recv' | 'buildClientHello' | 'buildClientHelloOld' | BUILD_CLIENT_HELLO_OLD | 'buildServerHello' | 'buildEncryptedExtension' | 'buildECDHEServerKeyExchange' | 'buildECDHEServerKeyExchangeWithSignature' | 'buildECDHClientKeyExchange'
    | BUILD_EARLY_DATA
    | 'buildCertificate' | 'buildCertificateVerify' | 'buildCertificateRequest' | 'buildChangeCipherSpec' | BUILD_HEARTBEAT | 'buildFinished' | 'buildAlert' | 'buildNewSessionTicket' | 'buildServerHelloDone'
    | 'buildRecord' | 'splitHandshakeRecord' | 'fragmentHandshakeRecord' | 'genCertificatePrivateKey' | 'getCertificate' | 'changeCertificate' | 'reEncryptRSAClientKeyExchange'
    | BUILD_CLIENT_KEY_EXCHANGE | GENERATE_PRE_MASTER_SECRET
    | 'buildInvalidPaddingRSAClientKeyExchange' | 'changeVerifyData' | 'changeProtocolVersion' | 'encrypt' | 'decrypt' | 'generateRandom' | BYTES | 'close'
    | 'generateTicket' | 'generatePSK' | 'setUpPSK' | SET_TICKET_AGE_MILLIS | 'generateEmptyCertificate' | 'generateVerifyData'
    | 'prepareEndpointInjection'
    | 'addRenegotiationInfoExtension' | 'addCKSExtension' | 'addClientCertificateTypeExtension' | 'addServerCertificateTypeExtension' | 'addSessionTicketExtension' | 'addECHExtension' | 'buildRetryConfigExtension' | BUILD_APPLICATION_DATA | ADD_OID_FILTERS_EXTENSION
    ;

maude_constant_list:
    'c' '[' (maude_constant+ | application_data_payload | early_data_payload) ']'
    ;

application_data_payload:
    APPLICATION_DATA_PAYLOAD LPAREN nonce RPAREN
    ;

early_data_payload:
    EARLY_DATA
    ;

maude_constant:
      alert_constant | protocol_type_constant | protocol_version_constant | handshake_type_constant | ciphersuite_constant | certificate_type_constant
    | compression_constant | signature_and_hash_algorithm_constant | named_group_constant | psk_key_exchange_mode | msg_size_constant | curve_type_constant | padding_pattern_constant | number_constant | 'true' | 'false' | session_id_constant | session_id_size_constant | oid_filter_constant | ocsp_response_constant
    | ec_point_format_constant
    | byte_reference
    | client_key_exchange_field_constant
    ;

client_key_exchange_field_constant:
    ENCRYPTED_PRE_MASTER_SECRET | PSK_IDENTITY
    ;

padding_pattern_constant:
    'zero' | 'non-zero'
    ;

alert_constant:
    alert_level | alert_description
    ;

alert_level:
    'fatal' | 'warn'
    ;

alert_description:
    'close-notify' | 'unexpected-message' | 'bad-record-mac' | 'record-overflow' | 'decompression-failure'
    | 'handshake-failure' | 'no-certificate' | 'bad-certificate' | 'unsupported-certificate' | 'certificate-revoked'
    | 'certificate-expired' | 'certificate-unknown' | 'illegal-parameter' | 'unknown-ca' | 'access-denied'
    | 'decode-error' | 'decrypt-error' | 'protocol-version' | 'insufficient-security' | 'internal-error'
    | 'inappropriate-fallback' | 'user-canceled' | 'no-renegotiation' | 'unsupported-extension' | 'missing-extension'
    ;

protocol_type_constant:
    'handshake' | 'alert' | 'change-cipher-spec' | 'application-data' | HEARTBEAT_CONTENT_TYPE
    ;

protocol_version_constant:
    'SSL-30' | 'TLS-10' | 'TLS-11' | 'TLS-12' | 'TLS-13' | UNKNOWN_VERSION
    ;

handshake_type_constant:
    'client-hello' | 'server-hello' |'certificate' | 'server-key-exchange'
    | 'certificate-request' | 'server-hello-done' | 'client-key-exchange'
    | 'certificate-verify' | 'finished'
    | 'hello-retry-request' | 'encrypted-extension' | 'new-session-ticket' | 'key-update-request'
    ;

ciphersuite_constant:
    'TLS-DHE-RSA-WITH-3DES-EDE-CBC-SHA' | 'TLS-DHE-RSA-WITH-AES-256-CBC-SHA' | 'TLS-DHE-RSA-WITH-AES-128-CBC-SHA'
    | 'TLS-DH-anon-WITH-AES-128-CBC-SHA' | 'TLS-RSA-WITH-AES-256-CBC-SHA' | 'TLS-RSA-WITH-AES-128-CBC-SHA'
    | 'TLS-RSA-WITH-NULL-MD5' | 'TLS-RSA-WITH-NULL-SHA' | TLS_RSA_PSK_WITH_AES_128_CBC_SHA | 'TLS-PSK-WITH-AES-256-CBC-SHA' | 'TLS-PSK-WITH-AES-128-CBC-SHA256'
    | 'TLS-PSK-WITH-AES-256-CBC-SHA384' | 'TLS-PSK-WITH-AES-128-CBC-SHA' | 'TLS-PSK-WITH-CHACHA20-POLY1305-SHA256' | 'TLS-PSK-WITH-NULL-SHA256' | 'TLS-PSK-WITH-NULL-SHA384'
    | 'TLS-PSK-WITH-NULL-SHA' | 'TLS-ECDHE-RSA-WITH-AES-256-CBC-SHA' | 'TLS-ECDHE-RSA-WITH-AES-128-CBC-SHA' | 'TLS-ECDHE-ECDSA-WITH-AES-256-CBC-SHA'
    | 'TLS-ECDHE-ECDSA-WITH-AES-128-CBC-SHA' | 'TLS-ECDHE-RSA-WITH-RC4-128-SHA' | 'TLS-ECDHE-ECDSA-WITH-RC4-128-SHA'
    | 'TLS-ECDHE-RSA-WITH-3DES-EDE-CBC-SHA' | 'TLS-ECDHE-ECDSA-WITH-3DES-EDE-CBC-SHA' | 'TLS-ECDHE-RSA-WITH-AES-128-CBC-SHA256'
    | 'TLS-ECDHE-ECDSA-WITH-AES-128-CBC-SHA256' | 'TLS-ECDHE-RSA-WITH-AES-256-CBC-SHA384' | 'TLS-ECDHE-ECDSA-WITH-AES-256-CBC-SHA384'
    | 'TLS-ECDHE-ECDSA-WITH-NULL-SHA' | 'TLS-ECDHE-PSK-WITH-NULL-SHA256' | 'TLS-ECDHE-PSK-WITH-AES-128-CBC-SHA256' | 'TLS-ECDH-RSA-WITH-AES-256-CBC-SHA'
    | 'TLS-ECDH-RSA-WITH-AES-128-CBC-SHA' | 'TLS-ECDH-ECDSA-WITH-AES-256-CBC-SHA' | 'TLS-ECDH-ECDSA-WITH-AES-128-CBC-SHA'
    | 'TLS-ECDH-RSA-WITH-RC4-128-SHA' | 'TLS-ECDH-ECDSA-WITH-RC4-128-SHA' | 'TLS-ECDH-RSA-WITH-3DES-EDE-CBC-SHA'
    | 'TLS-ECDH-ECDSA-WITH-3DES-EDE-CBC-SHA' | 'TLS-ECDH-RSA-WITH-AES-128-CBC-SHA256' | 'TLS-ECDH-ECDSA-WITH-AES-128-CBC-SHA256'
    | 'TLS-ECDH-RSA-WITH-AES-256-CBC-SHA384' | 'TLS-ECDH-ECDSA-WITH-AES-256-CBC-SHA384' | 'TLS-DHE-RSA-WITH-AES-256-CBC-SHA256'
    | 'TLS-DHE-RSA-WITH-AES-128-CBC-SHA256' | 'TLS-RSA-WITH-AES-256-CBC-SHA256' | 'TLS-RSA-WITH-AES-128-CBC-SHA256'
    | 'TLS-RSA-WITH-NULL-SHA256' | 'TLS-DHE-PSK-WITH-AES-128-CBC-SHA256' | 'TLS-DHE-PSK-WITH-NULL-SHA256' | 'TLS-DHE-PSK-WITH-AES-256-CBC-SHA384'
    | 'TLS-DHE-PSK-WITH-NULL-SHA384' | 'TLS-RSA-WITH-AES-128-GCM-SHA256' | 'TLS-RSA-WITH-AES-256-GCM-SHA384' | 'TLS-DHE-RSA-WITH-AES-128-GCM-SHA256'
    | 'TLS-DHE-RSA-WITH-AES-256-GCM-SHA384' | 'TLS-DH-anon-WITH-AES-256-GCM-SHA384' | 'TLS-PSK-WITH-AES-128-GCM-SHA256'
    | 'TLS-PSK-WITH-AES-256-GCM-SHA384' | 'TLS-DHE-PSK-WITH-AES-128-GCM-SHA256' | 'TLS-DHE-PSK-WITH-AES-256-GCM-SHA384'
    | 'TLS-ECDHE-ECDSA-WITH-AES-128-GCM-SHA256' | 'TLS-ECDHE-ECDSA-WITH-AES-256-GCM-SHA384' | 'TLS-ECDH-ECDSA-WITH-AES-128-GCM-SHA256'
    | 'TLS-ECDH-ECDSA-WITH-AES-256-GCM-SHA384' | 'TLS-ECDHE-RSA-WITH-AES-128-GCM-SHA256' | 'TLS-ECDHE-RSA-WITH-AES-256-GCM-SHA384'
    | 'TLS-ECDH-RSA-WITH-AES-128-GCM-SHA256' | 'TLS-ECDH-RSA-WITH-AES-256-GCM-SHA384' | 'TLS-RSA-WITH-AES-128-CCM-8' | 'TLS-RSA-WITH-AES-256-CCM-8'
    | 'TLS-ECDHE-ECDSA-WITH-AES-128-CCM' | 'TLS-ECDHE-ECDSA-WITH-AES-128-CCM-8' | 'TLS-ECDHE-ECDSA-WITH-AES-256-CCM-8' | 'TLS-PSK-WITH-AES-128-CCM'
    | 'TLS-PSK-WITH-AES-256-CCM' | 'TLS-PSK-WITH-AES-128-CCM-8' | 'TLS-PSK-WITH-AES-256-CCM-8' | 'TLS-DHE-PSK-WITH-AES-128-CCM' | 'TLS-DHE-PSK-WITH-AES-256-CCM'
    | 'TLS-AES-128-CCM-SHA256' | 'TLS-AES-128-CCM-8-SHA256' | 'TLS-AES-128-GCM-SHA256' | 'TLS-AES-256-GCM-SHA384'
    ;

compression_constant:
    'no-compression' | 'zlib-compression' | 'invalid-compression'
    ;

signature_and_hash_algorithm_constant:
    LBRACE signature_constant COMMA hash_constant RBRACE;

signature_constant:
    'anon' | 'rsa' | 'rsa-pss-rsae' | 'rsa-pss-pss' | 'ecdsa' | 'dsa'
    ;

hash_constant:
    'sha' | SHA1 | 'sha224' | 'sha256' | 'sha384' | 'sha512' | 'md5'
    ;

named_group_constant:
    'secp160k1' | 'secp160r1' | 'secp160r2' | 'secp192k1' | 'secp192r1' | 'secp224r1' | 'secp224k1' | 'secp256r1' | 'secp256k1' | 'x25519'
    | 'secp384r1' | 'secp521r1' | 'ffdhe2048' | 'ffdhe3072' | 'ffdhe4096' | 'ffdhe6144' | 'ffdhe8192'
    ;

ec_point_format_constant:
    'uncompressed'
    ;

psk_key_exchange_mode:
    'psk-ke' | 'psk-dhe-ke'
    ;

msg_size_constant:
    'valid' | 'smaller' | 'larger' | 'maxSize' | 'minSize'
    ;

curve_type_constant:
    'namedcurve'
    ;

certificate_type_constant:
    'rsa-sign' | 'dss-sign' | 'rsa-fixed-dh' | 'dss-fixed-dh' | 'ecdsa-sign' | 'rsa-fixed-ecdh' | 'ecdsa-fixed-ecdh'
    ;

other_constant:
    'prvkey-path' | 'cert-path' | 'ca-names'
    ;

number_constant:
    NAT
    ;

session_id_constant:
    SESSION_ID LPAREN (NAT | msg_size_constant) RPAREN
    ;

session_id_size_constant:
    SESSION_ID_SIZE LPAREN NAT RPAREN
    ;

oid_filter_constant:
    'oidFilter' LPAREN certificate_extension_oid COMMA oid_filter_value (COMMA oid_filter_value)* RPAREN
    ;

ocsp_response_constant:
    OCSP_FIXTURE_ID
    ;

certificate_extension_oid:
    'key-usage' | 'extended-key-usage'
    ;

oid_filter_value:
    key_usage_value | extended_key_usage_value
    ;

key_usage_value:
    'digital-signature' | 'content-commitment' | 'key-encipherment' | 'data-encipherment'
    | 'key-agreement' | 'key-cert-sign' | 'crl-sign' | 'encipher-only' | 'decipher-only'
    ;

extended_key_usage_value:
    'server-auth' | 'client-auth' | 'code-signing' | 'email-protection' | 'time-stamping' | 'ocsp-signing'
    ;

// LEXER RULES
TID: [A-Za-z0-9_-]+ ( [ \t\r\n]* '.' [ \t\r\n]* [A-Za-z0-9_-]+ )+ ;
HEX_BYTES_LITERAL: '0' [xX] [0-9a-fA-F]+;
NAT: [0-9]+;
SEMI: ';';
LPAREN: '(';
RPAREN: ')';
LBRACE: '{';
RBRACE: '}';
COMMA: ',';
WS: [ \t\r\n]+ -> skip;
STRING_LITERAL: '"' ~["\r\n]* '"';
BUILD_APPLICATION_DATA: 'buildApplicationData';
APPLICATION_DATA_PAYLOAD: 'applicationData';
ADD_OID_FILTERS_EXTENSION: 'addOidFiltersExtension';
ADD_CERTIFICATE_ENTRY_STATUS_REQUEST_EXTENSION: 'addCertificateEntryStatusRequestExtension';
OCSP_FIXTURE_ID: 'good-leaf' | 'valid-for-leaf' | 'wrong-certificate' | 'malformed';
BUILD_EARLY_DATA: 'buildEarlyData';
EARLY_DATA: 'earlyData';
SET_TICKET_AGE_MILLIS: 'setTicketAgeMillis';
UNKNOWN_VERSION: 'UNKNOWN';
SESSION_ID_SIZE: 'sessionIdSize';
SESSION_ID: 'sessionId';
BUILD_CLIENT_HELLO_OLD: 'buildClientHello_old';
ZERO_NONCE: 'zeroNonce';
GENERATE_PRE_MASTER_SECRET: 'generatePreMasterSecret';
BUILD_CLIENT_KEY_EXCHANGE: 'buildClientKeyExchange';
ADD_HEARTBEAT_EXTENSION: 'addHeartbeatExtension';
BUILD_HEARTBEAT: 'buildHeartbeat';
BYTES: 'bytes';
HEARTBEAT_CONTENT_TYPE: 'heartbeat';
BYTE_REF: 'byteRef';
INVALID_BYTE_REF: 'invalidByteRef';
ENCRYPTED_PRE_MASTER_SECRET: 'encrypted-pre-master-secret';
PSK_IDENTITY: 'psk-identity';
TLS_RSA_PSK_WITH_AES_128_CBC_SHA: 'TLS-RSA-PSK-WITH-AES-128-CBC-SHA';
SHA1: 'sha1';
