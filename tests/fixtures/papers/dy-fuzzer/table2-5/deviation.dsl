BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: event = send and ruleMsgType = new_session_ticket and node = server and nthHandshake = 2
    Modifications: setM(newSessionTicketSize, bytes(0x02BC))
