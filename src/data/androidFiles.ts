export interface AndroidProjectFile {
  path: string;
  name: string;
  category:
    | 'Gradle & Config'
    | 'Manifest & Resources'
    | 'Router Drivers'
    | 'Networking & Models'
    | 'Local Storage & Workers'
    | 'Compose UI & ViewModel'
    | 'Documentation';
  language: 'kotlin' | 'xml' | 'markdown' | 'properties' | 'yaml';
  content: string;
}

const rawModules = import.meta.glob<string>(
  ['/android-project/**/*', '/android-project/.github/workflows/*.yml'],
  {
    query: '?raw',
    import: 'default',
    eager: true,
  }
);

function classifyFile(relativePath: string): {
  category: AndroidProjectFile['category'];
  language: AndroidProjectFile['language'];
} {
  const language: AndroidProjectFile['language'] = relativePath.endsWith('.xml')
    ? 'xml'
    : relativePath.endsWith('.md')
      ? 'markdown'
      : relativePath.endsWith('.yml') || relativePath.endsWith('.yaml')
        ? 'yaml'
        : relativePath.endsWith('.properties') || relativePath.endsWith('.pro')
          ? 'properties'
          : 'kotlin';

  if (relativePath === 'README.md') {
    return { category: 'Documentation', language };
  }
  if (
    relativePath.endsWith('.gradle.kts') ||
    relativePath.endsWith('.properties') ||
    relativePath.endsWith('.pro') ||
    relativePath.endsWith('.yml')
  ) {
    return { category: 'Gradle & Config', language };
  }
  if (relativePath.includes('/res/') || relativePath.endsWith('AndroidManifest.xml')) {
    return { category: 'Manifest & Resources', language };
  }
  if (relativePath.includes('/driver/')) {
    return { category: 'Router Drivers', language };
  }
  if (relativePath.includes('/network/') || relativePath.includes('/model/')) {
    return { category: 'Networking & Models', language };
  }
  if (relativePath.includes('/data/') || relativePath.includes('/worker/')) {
    return { category: 'Local Storage & Workers', language };
  }
  return { category: 'Compose UI & ViewModel', language };
}

export const ANDROID_PROJECT_FILES: AndroidProjectFile[] = Object.entries(rawModules)
  .map(([fullPath, content]) => {
    const relativePath = fullPath.replace(/^\/android-project\//, '');
    const name = relativePath.split('/').pop() || relativePath;
    const { category, language } = classifyFile(relativePath);
    return {
      path: relativePath,
      name,
      category,
      language,
      content,
    };
  })
  .sort((a, b) => a.path.localeCompare(b.path));

export const CATEGORY_ORDER: AndroidProjectFile['category'][] = [
  'Documentation',
  'Gradle & Config',
  'Manifest & Resources',
  'Router Drivers',
  'Networking & Models',
  'Local Storage & Workers',
  'Compose UI & ViewModel',
];
