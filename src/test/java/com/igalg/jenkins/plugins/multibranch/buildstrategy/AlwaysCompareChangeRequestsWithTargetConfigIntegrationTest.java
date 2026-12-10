package com.igalg.jenkins.plugins.multibranch.buildstrategy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.htmlunit.html.HtmlForm;
import org.jenkinsci.plugins.workflow.multibranch.WorkflowMultiBranchProject;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import jenkins.branch.BranchBuildStrategy;
import jenkins.branch.BranchSource;
import jenkins.plugins.git.GitSCMSource;

/**
 * Saving the job configuration page must keep the option: the form has to show the stored value,
 * otherwise the save clears it.
 */
@WithJenkins
class AlwaysCompareChangeRequestsWithTargetConfigIntegrationTest {

    @Test
    void should_keepOption_when_configurationPageSaved(JenkinsRule jenkins) throws Exception {
        // given every region strategy with the option on
        List<AbstractRegionBranchBuildStrategy> strategies = List.of(
                new IncludeRegionByFieldBranchBuildStrategy("foo/**"),
                new ExcludeRegionByFieldBranchBuildStrategy("bar/**"),
                new IncludeRegionByFileBranchBuildStrategy(".jenkinsIncludeFile"),
                new ExcludeRegionByFileBranchBuildStrategy(".jenkinsExcludeFile"));
        strategies.forEach(s -> s.setAlwaysCompareChangeRequestsWithTarget(true));

        WorkflowMultiBranchProject project = jenkins.createProject(WorkflowMultiBranchProject.class, "my_project");
        BranchSource branchSource = new BranchSource(new GitSCMSource("https://example.invalid/repo.git"));
        branchSource.setBuildStrategies(List.copyOf(strategies));
        project.getSourcesList().add(branchSource);

        // when the configuration page is saved without changes
        HtmlForm form = jenkins.createWebClient().getPage(project, "configure").getFormByName("config");
        jenkins.submit(form);

        // then every strategy still has the option on
        List<BranchBuildStrategy> saved = project.getSources().get(0).getBuildStrategies();
        assertEquals(strategies.size(), saved.size());
        for (BranchBuildStrategy strategy : saved) {
            assertTrue(((AbstractRegionBranchBuildStrategy) strategy).isAlwaysCompareChangeRequestsWithTarget(),
                    strategy.getClass().getSimpleName());
        }
    }
}
