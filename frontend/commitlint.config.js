// Conventional Commits 강제
// 정본: ../docs/conventions/git.md
export default {
  extends: ['@commitlint/config-conventional'],
  rules: {
    'type-enum': [
      2,
      'always',
      [
        'feat',
        'fix',
        'chore',
        'docs',
        'refactor',
        'test',
        'perf',
        'style',
        'ci',
        'build',
        'revert',
      ],
    ],
    'subject-max-length': [2, 'always', 72],
    'subject-min-length': [2, 'always', 3],
    'subject-empty': [2, 'never'],
    'type-empty': [2, 'never'],
    'subject-case': [0], // 한국어 허용
  },
};
