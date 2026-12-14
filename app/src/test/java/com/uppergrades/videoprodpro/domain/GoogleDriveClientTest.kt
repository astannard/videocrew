package com.uppergrades.videoprodpro.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class GoogleDriveClientTest {

    @Test
    fun `escapeDriveQueryLiteral escapes backslashes and single quotes`() {
        val escaped = HttpGoogleDriveClient.escapeDriveQueryLiteral("""Andy's \VideoCrew\ Scripts""")
        assertThat(escaped).isEqualTo("""Andy\'s \\VideoCrew\\ Scripts""")
    }

    @Test
    fun `parseFoldersPage identifies My Drive root folders and nextPageToken`() {
        val payload = """
            {
              "nextPageToken": "page-2",
              "files": [
                {
                  "id": "folder-nested",
                  "name": "VideoCrew",
                  "parents": ["other-parent"],
                  "modifiedTime": "2026-12-14T18:00:00.000Z"
                },
                {
                  "id": "folder-root",
                  "name": "VideoCrew",
                  "parents": ["my-drive-root-id"],
                  "modifiedTime": "2026-12-10T10:00:00.000Z"
                }
              ]
            }
        """.trimIndent()

        val page = HttpGoogleDriveClient.parseFoldersPage(
            responseBody = payload,
            myDriveRootId = "my-drive-root-id",
        )

        assertThat(page.nextPageToken).isEqualTo("page-2")
        assertThat(page.items).hasSize(2)
        assertThat(page.items[0].isInMyDriveRoot).isFalse()
        assertThat(page.items[1].id).isEqualTo("folder-root")
        assertThat(page.items[1].isInMyDriveRoot).isTrue()
    }

    @Test
    fun `parseChildrenPage parses folders, docs, markdown, and sizes`() {
        val payload = """
            {
              "files": [
                {
                  "id": "sub-1",
                  "name": "Episode 1",
                  "mimeType": "application/vnd.google-apps.folder",
                  "modifiedTime": "2026-12-14T12:00:00Z"
                },
                {
                  "id": "doc-1",
                  "name": "Opening Hook",
                  "mimeType": "application/vnd.google-apps.document",
                  "modifiedTime": "2026-12-14T13:00:00Z"
                },
                {
                  "id": "md-1",
                  "name": "01_intro.md",
                  "mimeType": "text/markdown",
                  "modifiedTime": "2026-12-14T14:00:00Z",
                  "size": "1420"
                }
              ]
            }
        """.trimIndent()

        val page = HttpGoogleDriveClient.parseChildrenPage(payload)
        assertThat(page.nextPageToken).isNull()
        assertThat(page.items).hasSize(3)
        assertThat(page.items[0].isFolder).isTrue()
        assertThat(page.items[1].mimeType).isEqualTo(GoogleDriveMimeTypes.GOOGLE_DOC)
        assertThat(page.items[2].sizeBytes).isEqualTo(1420L)
    }

    @Test
    fun `parseDriveErrorMessage maps status codes and extracts API error details`() {
        val apiJson = """{"error":{"code":403,"message":"Drive API has not been used in project."}}"""
        assertThat(HttpGoogleDriveClient.parseDriveErrorMessage(403, apiJson))
            .isEqualTo("Drive API has not been used in project.")
        assertThat(HttpGoogleDriveClient.parseDriveErrorMessage(401, ""))
            .contains("expired")
        assertThat(HttpGoogleDriveClient.parseDriveErrorMessage(429, ""))
            .contains("rate limit")
    }

    @Test
    fun `DriveScriptFile computes relativePath and fileTypeBadge accurately`() {
        val gdoc = DriveScriptFile(
            id = "1",
            name = "Launch Script",
            mimeType = GoogleDriveMimeTypes.GOOGLE_DOC,
            relativeFolderPath = "Season 1/Episode 2",
        )
        assertThat(gdoc.isGoogleDoc).isTrue()
        assertThat(gdoc.fileTypeBadge).isEqualTo("Google Doc")
        assertThat(gdoc.relativePath).isEqualTo("Season 1/Episode 2/Launch Script")

        val zip = DriveScriptFile(
            id = "2",
            name = "pack.zip",
            mimeType = GoogleDriveMimeTypes.ZIP,
        )
        assertThat(zip.isZip).isTrue()
        assertThat(zip.fileTypeBadge).isEqualTo("ZIP")
        assertThat(zip.relativePath).isEqualTo("pack.zip")
    }
}
