/*
 * The MIT License (MIT)
 *
 * Copyright (c) 2019 igalg
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package com.igalg.jenkins.plugins.multibranch.buildstrategy;

import static com.igalg.jenkins.plugins.multibranch.buildstrategy.BranchBuildStrategyHelper.buildSCMFileSystem;
import static com.igalg.jenkins.plugins.multibranch.buildstrategy.BranchBuildStrategyHelper.findMergeBaseRevision;
import static com.igalg.jenkins.plugins.multibranch.buildstrategy.BranchBuildStrategyHelper.getGitChangeSetList;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

import org.apache.commons.lang3.StringUtils;

import com.google.common.annotations.VisibleForTesting;

import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.model.TaskListener;
import hudson.plugins.git.GitChangeSet;
import hudson.scm.SCM;
import jenkins.branch.BranchBuildStrategy;
import jenkins.scm.api.SCMFileSystem;
import jenkins.scm.api.SCMHead;
import jenkins.scm.api.SCMRevision;
import jenkins.scm.api.SCMSource;
import jenkins.scm.api.SCMSourceOwner;
import jenkins.scm.api.mixin.ChangeRequestSCMRevision;

public abstract class AbstractBranchBuildStrategy extends BranchBuildStrategy {

    private static final Logger LOGGER = Logger.getLogger(AbstractBranchBuildStrategy.class.getName());

    public enum Strategy {
        INCLUDED, EXCLUDED
    }

    private final Strategy strategy;

    protected AbstractBranchBuildStrategy(Strategy strategy) {
        this.strategy = strategy;
    }

    @Override
    public boolean isAutomaticBuild(@NonNull SCMSource source, @NonNull SCMHead head, @NonNull SCMRevision currRevision, SCMRevision lastBuiltRevision, SCMRevision lastSeenRevision, @NonNull TaskListener listener) {
        try {
            // verify source owner
            final SCMSourceOwner owner = source.getOwner();
            if (owner == null) {
                LOGGER.severe("Error verify SCM source owner");
                return true;
            }

            // Determine if this is a change request (PR) or a regular branch
            final boolean isChangeRequest = currRevision instanceof ChangeRequestSCMRevision;

            // build SCM object
            final SCM scm = source.build(head, currRevision);

            // build SCM file system
            final SCMFileSystem fileSystem = buildSCMFileSystem(source, head, currRevision, scm, owner);
            if (fileSystem == null) {
                LOGGER.severe("Error build SCM file system");
                return true;
            }

            // get patterns
            final Set<String> patterns = getPatterns(fileSystem);
            if (patterns.isEmpty()) {
                boolean build = strategy == Strategy.EXCLUDED;
                LOGGER.info(() -> String.format("No pattern with strategy: %s, building=%s", strategy, build));
                return build;
            }

            if (isChangeRequest) {
                // If this is the first build of a change request, or the strategy asks for it on every build,
                // compare against the target.
                if (lastBuiltRevision == null || compareChangeRequestsWithTarget()) {
                    lastBuiltRevision = ((ChangeRequestSCMRevision<?>) currRevision).getTarget();
                }
            } else if (lastBuiltRevision == null) {
                // If this is the first build of a branch, optionally compare against its merge base with the
                // configured base branch instead of the whole branch history.
                final String baseBranch = getBaseBranchForNewBranches();
                if (StringUtils.isNotBlank(baseBranch)) {
                    lastBuiltRevision = findMergeBaseRevision(source, head, fileSystem, baseBranch, owner, listener);
                }
            }

            // collect all changes from previous build
            final List<GitChangeSet> changeSets = getGitChangeSetList(fileSystem, head, lastBuiltRevision);

            // get expressions to check matching to pattern
            final Set<String> expressions = getExpressions(changeSets);

            LOGGER.fine(() -> String.format("Strategy: %s, isChangeRequest: %s, patterns: [%s], expressions: [%s]", strategy, isChangeRequest, String.join(", ", patterns), String.join(", ", expressions)));

            return shouldRunBuild(patterns, expressions, isChangeRequest);
        } catch (final Exception e) {
            LOGGER.severe("Unexpected exception: " + e);

            if (e instanceof InterruptedException) {
                // clean up whatever needs to be handled before interrupting
                Thread.currentThread().interrupt();
            }

            // we don't want to cancel builds on unexpected exception
            return true;
        }
    }

    /**
     * Whether every build of a change request is compared with the change request's target,
     * not only the first one. By default later builds are compared with the last built revision.
     */
    boolean compareChangeRequestsWithTarget() {
        return false;
    }

    /**
     * Name of the branch to compare a branch without previous build against.
     *
     * @return the base branch name, or {@code null} to compare against the whole branch history
     */
    @CheckForNull
    String getBaseBranchForNewBranches() {
        return null;
    }

    @VisibleForTesting
    abstract Set<String> getPatterns(SCMFileSystem fileSystem) throws IOException, InterruptedException;

    @VisibleForTesting
    abstract Set<String> getExpressions(List<GitChangeSet> changeSets);

    @VisibleForTesting
    abstract boolean shouldRunBuild(Set<String> patterns, Set<String> expressions, boolean isChangeRequest);
}
