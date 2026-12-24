// GitHub Releases source used by electron-updater and the in-app release links.
const GITHUB_OWNER = "radcatyou45-art";
const GITHUB_REPO = "PERRY-Visuals";
const GITHUB_BRANCH = "main";

module.exports = {
  githubOwner: GITHUB_OWNER,
  githubRepo: GITHUB_REPO,
  githubBranch: GITHUB_BRANCH,
  get manifestUrl() {
    return `https://raw.githubusercontent.com/${GITHUB_OWNER}/${GITHUB_REPO}/${GITHUB_BRANCH}/updates/manifest.json`;
  },
  get releasesUrl() {
    return `https://github.com/${GITHUB_OWNER}/${GITHUB_REPO}/releases`;
  }
};
