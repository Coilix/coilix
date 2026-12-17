import type {SidebarsConfig} from '@docusaurus/plugin-content-docs';

const sidebars: SidebarsConfig = {
  docs: [
    {
      type: 'category',
      label: 'Getting started',
      collapsed: false,
      items: ['getting-started/first-application'],
    },
    {
      type: 'category',
      label: 'Guides',
      collapsed: false,
      items: ['guides/bean-lifecycle', 'guides/bean-scopes', 'guides/choosing-beans', 'guides/value-types', 'guides/profiles-and-conditions', 'guides/testing', 'guides/generic-types', 'guides/tasks-and-scheduling', 'guides/replicas', 'guides/application-events', 'guides/fatal-errors', 'guides/cats-effect', 'guides/background-processors', 'guides/health-and-diagnostics', 'guides/logging', 'guides/kafka', 'guides/protobuf', 'guides/security', 'guides/http-endpoints', 'guides/json', 'guides/graphql', 'guides/caches', 'guides/translations', 'guides/keycloak', 'guides/keycloak-admin', 'guides/metrics', 'guides/registries', 'guides/entities'],
    },
  ],
};

export default sidebars;
