# Releasing and consuming Numou Core

## Release trigger

Numou Core publishes its Maven artifacts to GitHub Packages from the Core reactor at `core/pom.xml`.

1. Ensure the Core reactor passes the repository CI and the intended release commit is on `main`.
2. Create and push a semantic-version tag with a `v` prefix, for example:

   ```bash
   git tag -a v0.1.0 -m "Numou Core 0.1.0"
   git push origin v0.1.0
   ```

3. The **Release and Publish Numou Maven Packages** workflow derives Maven version `0.1.0` from tag `v0.1.0`, updates the versions in the Core reactor for the build workspace, runs Maven deploy, verifies package resolution from a clean local repository, and creates the GitHub Release with generated notes.

A manual `workflow_dispatch` is also available for publishing an explicit semantic version without creating a GitHub Release. Do not use a snapshot version for a release.

## Published coordinates

- Group: `tech.kayys.numou`
- Version: the semantic version from the release tag (without the leading `v`)
- Maven repository: `https://maven.pkg.github.com/andalus-ai/numu`
- Parent: `tech.kayys.numou:numou-parent:<version>`
- BOM: `tech.kayys.numou:numou-bom:<version>`

The release publishes the buildable Core-owned reactor artifacts, including its parent, BOM, framework contracts, runtime and adapters. The legacy `numou-reliability-adapter` is temporarily excluded: its PostgreSQL audit adapter still imports `numou-security-spi`, which is owned by the extracted `numou-security` repository and is not part of the Core reactor. That adapter must be relocated to the Security repository before it can be published independently. This avoids reintroducing an extracted capability into Core or making Core release depend on a not-yet-published Security artifact. Other extracted business-capability repositories remain independently owned and published.

## Consumer Maven configuration

Configure credentials for the repository using a GitHub token with package read access. Keep credentials outside the project POM, for example in the user's Maven `settings.xml`:

```xml
<settings>
  <servers>
    <server>
      <id>github</id>
      <username>YOUR_GITHUB_USERNAME</username>
      <password>YOUR_GITHUB_TOKEN</password>
    </server>
  </servers>
</settings>
```

Import the BOM and declare only the artifacts your application uses:

```xml
<repositories>
  <repository>
    <id>github</id>
    <url>https://maven.pkg.github.com/andalus-ai/numu</url>
  </repository>
</repositories>

<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>tech.kayys.numou</groupId>
      <artifactId>numou-bom</artifactId>
      <version>0.1.0</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>

<dependencies>
  <dependency>
    <groupId>tech.kayys.numou</groupId>
    <artifactId>numou-foundation-application</artifactId>
  </dependency>
  <dependency>
    <groupId>tech.kayys.numou</groupId>
    <artifactId>numou-runtime-host</artifactId>
    <version>0.1.0</version>
  </dependency>
</dependencies>
```

Replace `0.1.0` with the version you released. The BOM manages only the artifacts it declares; specify a version explicitly for artifacts not yet covered by it.

## Safety and ownership

- A tag is a release request; do not create or push a release tag until the source is approved.
- The workflow requires `contents: write` to create the GitHub Release and `packages: write` to publish Maven artifacts.
- Pull requests run Core reactor verification only; they never publish packages.
- Publishing uses the repository's `GITHUB_TOKEN`. If organization package policies prevent publication, configure the repository/org Actions permissions rather than placing a personal access token in source.
- This workflow publishes Core-owned artifacts only. Extracted capabilities are published from their own repositories and release pipelines.
