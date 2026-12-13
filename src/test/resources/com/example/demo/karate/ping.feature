Feature: Spring Ping Lab API contract

  Background:
    * url baseUrl

  Scenario: GET /ping returns pong and echoes the correlation id
    Given path 'ping'
    And header X-Correlation-Id = 'karate-corr-0001'
    When method GET
    Then status 200
    And match response == 'pong'
    And match responseHeaders['X-Correlation-Id'][0] == 'karate-corr-0001'

  Scenario: GET /ping generates a correlation id when absent
    Given path 'ping'
    When method GET
    Then status 200
    And match response == 'pong'
    And match responseHeaders['X-Correlation-Id'][0] != null

  Scenario: GET /whoami identifies the answering pod
    Given path 'whoami'
    When method GET
    Then status 200
    And match response contains 'pong from '

  Scenario: unknown path is a 404
    Given path 'nope'
    When method GET
    Then status 404

  Scenario: Actuator health is UP
    Given path 'actuator', 'health'
    When method GET
    Then status 200
    And match response.status == 'UP'

  Scenario: Prometheus metrics endpoint exposes JVM/HTTP series
    Given path 'actuator', 'prometheus'
    When method GET
    Then status 200
    And match response contains '# HELP'
    And match response contains 'jvm_memory_used_bytes'
    And match response contains 'http_server_requests_seconds'

  Scenario: committed openapi.yaml documents both contract paths
    * def spec = read('classpath:openapi.yaml')
    * match spec.info.title == 'Spring Ping Lab API'
    * match spec.paths['/ping'].get.operationId == 'ping'
    * match spec.paths['/whoami'].get.operationId == 'whoami'
