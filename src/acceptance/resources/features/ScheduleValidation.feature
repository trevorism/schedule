Feature: Scheduled task validation
  A scheduled task must have a name, a supported http method, an endpoint, a supported type and a start date before it can be created

  Background:
    Given the schedule application is alive

  Scenario: A task without a name is rejected
    When a task is created without a name
    Then the request is rejected

  Scenario: A task without an endpoint is rejected
    When a task is created without an endpoint
    Then the request is rejected

  Scenario: A task without an http method defaults to post
    When a task is created without an http method
    Then the task is created successfully
    And the stored http method is "post"

  Scenario Outline: The unsupported http method <httpMethod> is rejected
    When a task is created with the http method "<httpMethod>"
    Then the request is rejected

    Examples:
      | httpMethod |
      | execute    |
      | head       |
      | options    |

  Scenario Outline: The http method <httpMethod> is stored lowercase
    When a task is created with the http method "<httpMethod>"
    Then the task is created successfully
    And the stored http method is "<stored>"

    Examples:
      | httpMethod | stored |
      | GET        | get    |
      | Post       | post   |
      | DELETE     | delete |

  Scenario: A task name is stored lowercase
    When a task is created with the name "MixedCase-Acceptance-Task"
    Then the task is created successfully
    And the stored name is "mixedcase-acceptance-task"

  Scenario: An endpoint without a scheme is prefixed with https
    When a task is created with the endpoint "schedule.action.trevorism.com/ping"
    Then the task is created successfully
    And the stored endpoint is "https://schedule.action.trevorism.com/ping"

  Scenario Outline: The unsupported type <type> is rejected
    When a task is created with the type "<type>"
    Then the request is rejected

    Examples:
      | type    |
      | monthly |
      | minute  |

  Scenario Outline: The type <type> is stored lowercase
    When a task is created with the type "<type>"
    Then the task is created successfully
    And the stored task type is "<stored>"

    Examples:
      | type   | stored |
      | Daily  | daily  |
      | WEEKLY | weekly |

  Scenario: A task without a type defaults to immediate
    When a task is created without a type
    Then the task is created successfully
    And the stored task type is "immediate"

  Scenario: A task without a start date is rejected
    When a task is created without a start date
    Then the request is rejected
