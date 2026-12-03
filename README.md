# Multibranch build strategy extension

## Purpose

This plugin provides additional configuration to prevent multibranch projects from triggering new builds based on
include or exclude regions in source repository or existence of a specific phrase in commit message of latest added
commit.

Each region uses [ant pattern matching](https://ant.apache.org/manual/dirtasks.html), and must be separated by a new
line. Any commented line should start by **#**.

Each message uses Java pattern matching based on standard java.util.regex package, and must be separated
by a new line.

### Examples

- Excluding html and jpeg changes to trigger builds
    ```
    src/main/web/**/*.html
    src/main/web/**/*.jpeg
    ```

- Any changes on java files will trigger build
    ```
    src/main/java/**/*.java
    ```

- Prevent to trigger build for commits containing [ci-skip] or [maven-release-plugin] phrases somewhere in commit message
    ```
    .*\[ci\-skip\].*
    .*\[maven\-release\-plugin\].*
    ```

## Setup

Let's say you don't want your CI to run on `README.md`, `.gitignore`, any `.html` file changes or for commits that
contain specific phrase in commit message

![Multibranch build strategy extension](/images/strategy_selection.png "strategy selection")

1. On multibranch job configuration, in _Branch Sources_ go to _Build Strategies_ section, click **Add** button and
   select one of the available options provided by the plugin, e.g. _Cancel build by excluded regions strategy_ or _Cancel build by excluded commit messages strategy_

![Multibranch build strategy extension](/images/exclusion_field.png "strategy configuration")

2. Fill the textarea with proper exclusions:
   ```
   README.md
   .gitignore
   **/*.html
   ```

This can also be achieved by excluding using a file directly in the repository containing the regions

![Multibranch build strategy extension](/images/exclusion_file.png "strategy configuration")

### Change requests

By default the first build of a change request (pull request, merge request) is compared with its target branch, and
every later build with the last built revision. When several jobs build different regions of one repository, a commit
that touches only one region builds only that job, and the other jobs report no status on the newest commit, even if
an earlier commit of the change request did touch their regions.

Check _Always compare change requests with their target_ in a region strategy to compare every build of a change
request with its target branch instead, so each job decides on all the changes of the change request. Branches and
tags are not affected. With Job DSL:

```groovy
buildStrategies {
    includeRegionByFieldBranchBuildStrategy {
        includedRegions('modules/foo/**')
        alwaysCompareChangeRequestsWithTarget(true)
    }
}
```
