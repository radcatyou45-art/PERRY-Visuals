// Перед публикацией замените owner и repo на ваш GitHub-репозиторий.
// Репозиторий должен быть публичным для автоматической загрузки обновлений.
const GITHUB_OWNER = "YOUR_GITHUB_USERNAME";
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
