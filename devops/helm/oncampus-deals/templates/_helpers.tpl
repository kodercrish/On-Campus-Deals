{{/* Labels every object of the release carries. */}}
{{- define "oncampus.labels" -}}
app.kubernetes.io/part-of: oncampus-deals
app.kubernetes.io/managed-by: {{ .Release.Service }}
helm.sh/chart: {{ .Chart.Name }}-{{ .Chart.Version }}
{{- end }}

{{/*
Vault Agent annotations: an init container fetches the secret at <secretPath>/<name> and writes it
to /vault/secrets/env as "export KEY='value'" lines, which the container sources before starting.
Call with (dict "name" "auth" "root" $).
*/}}
{{- define "oncampus.vaultAnnotations" -}}
vault.hashicorp.com/agent-inject: "true"
vault.hashicorp.com/agent-pre-populate-only: "true"
vault.hashicorp.com/role: {{ .name | quote }}
vault.hashicorp.com/agent-inject-secret-env: {{ printf "%s/%s" .root.Values.vault.secretPath .name | quote }}
vault.hashicorp.com/agent-inject-template-env: |
  {{ printf "{{- with secret \"%s/%s\" -}}" .root.Values.vault.secretPath .name }}
  {{ "{{- range $k, $v := .Data.data }}" }}
  export {{ "{{ $k }}" }}='{{ "{{ $v }}" }}'
  {{ "{{- end }}" }}
  {{ "{{- end }}" }}
{{- end }}
