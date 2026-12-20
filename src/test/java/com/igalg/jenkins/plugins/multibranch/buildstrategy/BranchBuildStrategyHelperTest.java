package com.igalg.jenkins.plugins.multibranch.buildstrategy;

import static com.igalg.jenkins.plugins.multibranch.buildstrategy.BranchBuildStrategyHelper.buildSCMFileSystem;
import static com.igalg.jenkins.plugins.multibranch.buildstrategy.BranchBuildStrategyHelper.getGitChangeSetList;
import static com.igalg.jenkins.plugins.multibranch.buildstrategy.BranchBuildStrategyHelper.getPatternsFromFile;
import static com.igalg.jenkins.plugins.multibranch.buildstrategy.BranchBuildStrategyHelper.toPatterns;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;

import hudson.scm.SCM;
import jenkins.scm.api.SCMFile;
import jenkins.scm.api.SCMFileSystem;
import jenkins.scm.api.SCMHead;
import jenkins.scm.api.SCMRevision;
import jenkins.scm.api.SCMSource;
import jenkins.scm.api.SCMSourceOwner;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BranchBuildStrategyHelperTest {

    @Mock
    private SCMFileSystem fileSystem;

    @Mock
    private SCMFile root;

    @Mock
    private SCMFile child;

    @Test
    void should_return_setOfPatternsFromFile() throws IOException, InterruptedException {
        // given
        String filePath = "my_file";

        given(fileSystem.getRoot()).willReturn(root);
        given(root.child(filePath)).willReturn(child);
        given(child.exists()).willReturn(true);
        given(child.isFile()).willReturn(true);
        given(child.contentAsString()).willReturn("/foo/bar/**");

        // when
        Set<String> patterns = getPatternsFromFile(fileSystem, filePath);

        // then
        assertEquals(1, patterns.size());
        assertEquals("foo/bar/**", patterns.iterator().next());
    }

    @Test
    void should_return_empty_when_fileDoesNotExist() throws IOException, InterruptedException {
        // given
        String filePath= "my_file";

        given(fileSystem.getRoot()).willReturn(root);
        given(root.child(filePath)).willReturn(child);
        given(child.exists()).willReturn(false);

        // when
        Set<String> patterns = getPatternsFromFile(fileSystem, filePath);

        // then
        assertTrue(patterns.isEmpty());
        then(child).should(never()).contentAsString();
    }

    @Test
    void should_return_empty_when_fileNotAFile() throws IOException, InterruptedException {
        // given
        String filePath = "my_file";

        given(fileSystem.getRoot()).willReturn(root);
        given(root.child(filePath)).willReturn(child);
        given(child.exists()).willReturn(true);
        given(child.isFile()).willReturn(false);

        // when
        Set<String> patterns = getPatternsFromFile(fileSystem, filePath);

        // then
        assertTrue(patterns.isEmpty());
        then(child).should(never()).contentAsString();
    }

    @Test
    void should_notThrow_when_nonGitRevisionIsShorterThanHash() throws Exception {
        // given
        SCMSource source = mock(SCMSource.class);
        SCMHead head = mock(SCMHead.class);
        SCMRevision revision = mock(SCMRevision.class);
        given(revision.toString()).willReturn("4");
        SCM scm = mock(SCM.class);
        SCMSourceOwner owner = mock(SCMSourceOwner.class);

        // when / then
        assertNull(buildSCMFileSystem(source, head, revision, scm, owner));
    }

    @Test
    void should_passShortNonGitRevisionDirectlyToChangesSince() throws Exception {
        // given
        SCMHead head = mock(SCMHead.class);
        SCMRevision revision = mock(SCMRevision.class);
        given(revision.toString()).willReturn("4");

        // when / then
        assertDoesNotThrow(() -> getGitChangeSetList(fileSystem, head, revision));
        then(fileSystem).should().changesSince(eq(revision), any(ByteArrayOutputStream.class));
    }

    @Test
    void should_propagate_exception_when_fileCannotBeRead() throws IOException, InterruptedException {
        // given
        String filePath = "my_file";

        given(fileSystem.getRoot()).willReturn(root);
        given(root.child(filePath)).willReturn(child);
        given(child.exists()).willReturn(true);
        given(child.isFile()).willReturn(true);
        given(child.contentAsString()).willThrow(IOException.class);

        // when / then
        assertThrows(IOException.class, () -> getPatternsFromFile(fileSystem, filePath));
    }

    @Test
    void should_propagate_exception_when_fileLookupFails() throws IOException, InterruptedException {
        // given
        String filePath = "my_file";

        given(fileSystem.getRoot()).willReturn(root);
        given(root.child(filePath)).willReturn(child);
        given(child.exists()).willThrow(IOException.class);

        // when / then
        assertThrows(IOException.class, () -> getPatternsFromFile(fileSystem, filePath));
    }

    @Test
    void should_returnEmpty_when_valueIsNull() {
        // when
        Set<String> patterns = toPatterns(null);

        // then
        assertTrue(patterns.isEmpty());
    }

    @Test
    void should_returnEmpty_when_valueIsEmpty() {
        // when
        Set<String> patterns = toPatterns("");

        // then
        assertTrue(patterns.isEmpty());
    }

    @Test
    void should_returnCleanedUpPatterns() {
        // given
        String value = """
            # some comments\
            
            \
            
            path/foo/**\
            
            /path/bar/**\
            
            """;

        // when
        Set<String> patterns = toPatterns(value);

        // then
        assertEquals(2, patterns.size());
        assertTrue(patterns.contains("path/foo/**"));
        assertTrue(patterns.contains("path/bar/**"));
    }
}
