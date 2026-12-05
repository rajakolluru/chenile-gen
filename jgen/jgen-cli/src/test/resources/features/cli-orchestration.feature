Feature: JGen CLI orchestration
  CLI modes keep their precedence and execute only their own OWIZ branch.

  Scenario Outline: Earlier modes take precedence without touching input or config files
    When I run JGen with arguments
      """
      <arguments>
      """
    Then JGen succeeds and prints "<output>"
    And JGen does not read or close standard input
    And no configuration or sample is written

    Examples:
      | arguments | output |
      | ["--completion", "bash", "--search", "ignored", "--extensions", "--fetch", "missing", "-e", "unused"] | _jgen |
      | ["--search", "chenile-service", "--offline", "--extensions", "-l", "--fetch", "missing", "-e", "unused"] | installed/chenile-service |
      | ["--extensions", "--list-blueprints", "-l", "--fetch", "missing", "-e", "unused"] | Template engines: |
      | ["--list-blueprints", "-l", "--fetch", "missing", "-e", "unused"] | chenile-service |
      | ["-l", "--fetch", "missing", "-e", "unused"] | Installed blueprints: |
      | ["--fetch", "chenile-service", "-r", "missing", "-g", "missing", "-e", "unused"] | Blueprint   chenile-service |

  Scenario: Samples validate their options before emitting a configuration
    When I run JGen with arguments
      """
      ["-g", "chenile-service", "-e", "unused"]
      """
    Then JGen fails and reports "-g requires -o"
    And no configuration or sample is written
    And JGen does not read or close standard input

  Scenario: File generation and regeneration use their own chains
    Given a service input file
    When I generate the service from the input file
    Then the generated service has a generation record
    And JGen does not read or close standard input
    When I regenerate the service with lower priority sample options
    Then JGen succeeds and prints "Report:"
    And regeneration writes a separate project and comparison report
    And no configuration or sample is written
    And JGen does not read or close standard input

  Scenario: Invalid supplied inputs stop before writing a project
    Given a service input file with an invalid version
    When I generate the service from the input file
    Then JGen fails and reports "error(s) for blueprint chenile-service"
    And no service project is written
    And JGen does not read or close standard input

  Scenario: A missing blueprint stops the generation chain gracefully
    Given an input file without a blueprint
    When I generate the service from the input file
    Then JGen succeeds and prints "No blueprints specified in the file"
    And no service project is written
    And JGen does not read or close standard input

  Scenario: Interactive generation selects a configuration and collects service inputs
    Given interactive answers selecting a named configuration and service blueprint
    When I generate the service interactively
    Then JGen succeeds and prints "team.json"
    And the generated service has a generation record
    And JGen leaves interactive standard input open
