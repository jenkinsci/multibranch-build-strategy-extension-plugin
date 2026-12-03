package com.igalg.jenkins.plugins.multibranch.buildstrategy;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import hudson.model.TaskListener;
import hudson.plugins.git.GitChangeSet;
import hudson.scm.SCM;
import jenkins.plugins.git.AbstractGitSCMSource.SCMRevisionImpl;
import jenkins.plugins.git.GitSCMFileSystem;
import jenkins.plugins.git.GitSCMSource;
import jenkins.scm.api.SCMFileSystem;
import jenkins.scm.api.SCMHead;
import jenkins.scm.api.SCMRevision;
import jenkins.scm.api.SCMSourceOwner;
import jenkins.scm.api.mixin.ChangeRequestSCMRevision;

@ExtendWith(MockitoExtension.class)
class AlwaysCompareChangeRequestsWithTargetTest {

    /** Include strategy with fixed patterns, so that the static helper can be mocked as a whole. */
    static class FixedIncludeRegionStrategy extends IncludeRegionBranchBuildStrategy {
        @Override
        Set<String> getPatterns(SCMFileSystem fileSystem) {
            return Collections.singleton("frontend/**");
        }
    }

    /** A strategy without the option, like the commit message strategy: keeps the default. */
    static class NoOptionStrategy extends AbstractBranchBuildStrategy {
        NoOptionStrategy() {
            super(Strategy.INCLUDED);
        }

        @Override
        Set<String> getPatterns(SCMFileSystem fileSystem) {
            return Collections.singleton("frontend/**");
        }

        @Override
        Set<String> getExpressions(List<GitChangeSet> changeSets) {
            Set<String> paths = new java.util.HashSet<>();
            changeSets.forEach(c -> c.getAffectedFiles().forEach(f -> paths.add(f.getPath())));
            return paths;
        }

        @Override
        boolean shouldRunBuild(Set<String> patterns, Set<String> expressions, boolean isChangeRequest) {
            return expressions.contains("frontend/app.js");
        }
    }

    @Mock
    SCMHead head;

    @Mock
    GitSCMSource source;

    @Mock
    SCMSourceOwner owner;

    @Mock
    SCM scm;

    @Mock
    GitSCMFileSystem fileSystem;

    @Mock
    TaskListener listener;

    @Mock
    SCMRevisionImpl lastBuiltRevision;

    @Mock
    SCMRevision targetRevision;

    @Mock
    ChangeRequestSCMRevision<?> changeRequestRevision;

    @Mock
    SCMRevisionImpl branchRevision;

    /** Changes since the target: the first MR commit touched frontend/. */
    List<GitChangeSet> sinceTarget;

    /** Changes since the last build: the newest MR commit touched backend/ only. */
    List<GitChangeSet> sinceLastBuild;

    @BeforeEach
    void setUp() {
        lenient().when(source.getOwner()).thenReturn(owner);
        sinceTarget = List.of(changeSet("frontend/app.js"), changeSet("backend/Service.cs"));
        sinceLastBuild = List.of(changeSet("backend/Service.cs"));
    }

    @Test
    void should_compareWithLastBuild_when_optionOff() {
        FixedIncludeRegionStrategy strategy = new FixedIncludeRegionStrategy();
        lenient().when(changeRequestRevision.getTarget()).thenReturn(targetRevision);

        try (MockedStatic<BranchBuildStrategyHelper> helper = mockHelper(changeRequestRevision)) {
            boolean build = strategy.isAutomaticBuild(source, head, changeRequestRevision, lastBuiltRevision, null, listener);

            assertFalse(build);
            helper.verify(() -> BranchBuildStrategyHelper.getGitChangeSetList(fileSystem, head, lastBuiltRevision));
            helper.verify(() -> BranchBuildStrategyHelper.getGitChangeSetList(fileSystem, head, targetRevision), never());
        }
    }

    @Test
    void should_compareWithTarget_when_optionOnAndChangeRequestWasBuiltBefore() {
        FixedIncludeRegionStrategy strategy = new FixedIncludeRegionStrategy();
        strategy.setAlwaysCompareChangeRequestsWithTarget(true);
        given(changeRequestRevision.getTarget()).willReturn(targetRevision);

        try (MockedStatic<BranchBuildStrategyHelper> helper = mockHelper(changeRequestRevision)) {
            boolean build = strategy.isAutomaticBuild(source, head, changeRequestRevision, lastBuiltRevision, null, listener);

            assertTrue(build);
            helper.verify(() -> BranchBuildStrategyHelper.getGitChangeSetList(fileSystem, head, targetRevision));
            helper.verify(() -> BranchBuildStrategyHelper.getGitChangeSetList(fileSystem, head, lastBuiltRevision), never());
        }
    }

    @Test
    void should_compareWithTarget_when_optionOnAndFirstBuildOfChangeRequest() {
        FixedIncludeRegionStrategy strategy = new FixedIncludeRegionStrategy();
        strategy.setAlwaysCompareChangeRequestsWithTarget(true);
        given(changeRequestRevision.getTarget()).willReturn(targetRevision);

        try (MockedStatic<BranchBuildStrategyHelper> helper = mockHelper(changeRequestRevision)) {
            boolean build = strategy.isAutomaticBuild(source, head, changeRequestRevision, null, null, listener);

            assertTrue(build);
            helper.verify(() -> BranchBuildStrategyHelper.getGitChangeSetList(fileSystem, head, targetRevision));
        }
    }

    @Test
    void should_compareWithLastBuild_when_optionOnAndNotChangeRequest() {
        FixedIncludeRegionStrategy strategy = new FixedIncludeRegionStrategy();
        strategy.setAlwaysCompareChangeRequestsWithTarget(true);

        try (MockedStatic<BranchBuildStrategyHelper> helper = mockHelper(branchRevision)) {
            boolean build = strategy.isAutomaticBuild(source, head, branchRevision, lastBuiltRevision, null, listener);

            assertFalse(build);
            helper.verify(() -> BranchBuildStrategyHelper.getGitChangeSetList(fileSystem, head, lastBuiltRevision));
        }
    }

    @Test
    void should_compareWithLastBuild_when_strategyHasNoOption() {
        NoOptionStrategy strategy = new NoOptionStrategy();
        lenient().when(changeRequestRevision.getTarget()).thenReturn(targetRevision);

        try (MockedStatic<BranchBuildStrategyHelper> helper = mockHelper(changeRequestRevision)) {
            boolean build = strategy.isAutomaticBuild(source, head, changeRequestRevision, lastBuiltRevision, null, listener);

            assertFalse(build);
            helper.verify(() -> BranchBuildStrategyHelper.getGitChangeSetList(fileSystem, head, lastBuiltRevision));
            helper.verify(() -> BranchBuildStrategyHelper.getGitChangeSetList(fileSystem, head, targetRevision), never());
        }
    }

    @Test
    void should_beOffByDefault() {
        assertFalse(new IncludeRegionByFieldBranchBuildStrategy("**").isAlwaysCompareChangeRequestsWithTarget());
        assertFalse(new ExcludeRegionByFieldBranchBuildStrategy("**").isAlwaysCompareChangeRequestsWithTarget());
    }

    private MockedStatic<BranchBuildStrategyHelper> mockHelper(SCMRevision currRevision) {
        given(source.build(head, currRevision)).willReturn(scm);
        MockedStatic<BranchBuildStrategyHelper> helper = mockStatic(BranchBuildStrategyHelper.class);
        helper.when(() -> BranchBuildStrategyHelper.buildSCMFileSystem(source, head, currRevision, scm, owner)).thenReturn(fileSystem);
        helper.when(() -> BranchBuildStrategyHelper.getGitChangeSetList(any(), any(), any())).thenReturn(Collections.emptyList());
        helper.when(() -> BranchBuildStrategyHelper.getGitChangeSetList(fileSystem, head, targetRevision)).thenReturn(sinceTarget);
        helper.when(() -> BranchBuildStrategyHelper.getGitChangeSetList(fileSystem, head, lastBuiltRevision)).thenReturn(sinceLastBuild);
        return helper;
    }

    private static GitChangeSet changeSet(String path) {
        GitChangeSet changeSet = mock(GitChangeSet.class);
        GitChangeSet.Path affected = mock(GitChangeSet.Path.class);
        lenient().when(affected.getPath()).thenReturn(path);
        lenient().when(changeSet.getAffectedFiles()).thenReturn(List.of(affected));
        return changeSet;
    }
}
