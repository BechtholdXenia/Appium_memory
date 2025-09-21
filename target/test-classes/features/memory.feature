Feature: Memory game basics

  Background:
    Given the memory game is open

  Scenario: Reset shows all question marks
    When I tap reset
    Then all tiles show question marks

  Scenario Outline: Flip two tiles increases turn counter
    When I flip two tiles at <r1>,<c1> and <r2>,<c2>
    Then the turn counter increases
    And the timer displays seconds

    Examples:
      | r1 | c1 | r2 | c2 |
      | 0  | 0  | 0  | 1  |
      | 1  | 2  | 2  | 2  |

  Scenario: Find any matching pair on the board
    When I find and match any pair
    Then the turn counter increases

  @single_run
  Scenario: Find as many pairs as possible within 90 seconds
    When I solve pairs for at most 90 seconds
    Then the turn counter increases


