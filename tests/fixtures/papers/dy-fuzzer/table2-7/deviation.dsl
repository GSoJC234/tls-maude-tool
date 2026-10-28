BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client
    Modifications: add(keyShares, [keyShare(secp256r1, client, 2)])
      and add(keyShares, [keyShare(secp256r1, client, 3)])
      and add(keyShares, [keyShare(secp256r1, client, 4)])
      and add(keyShares, [keyShare(secp256r1, client, 5)])
      and add(keyShares, [keyShare(secp256r1, client, 6)])
      and add(keyShares, [keyShare(secp256r1, client, 7)])
      and add(keyShares, [keyShare(secp256r1, client, 8)])
      and add(keyShares, [keyShare(secp256r1, client, 9)])
      and add(keyShares, [keyShare(secp256r1, client, 10)])
      and add(keyShares, [keyShare(secp256r1, client, 11)])
      and add(keyShares, [keyShare(secp256r1, client, 12)])
