/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** The git commit this build was made from; set by the image build. */
  readonly VITE_APP_VERSION?: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
