from __future__ import annotations

import os
import platform
import re
import sys
import unicodedata
from typing import Dict

from .. import __version__ as _OPENAPI_CORE_VERSION
from ..utils import Utils
from alibabacloud_gateway_spi import models as spi_models

# Official insights fields this SDK can confirm on its own. `d` carries the real
# OpenAPI core version without a leading "v". Dimensions the static helper
# cannot observe are reported with the unknown code "u". Callers cannot inject
# entries.
_ACUA_PREFIX = 'acua/0.5.0'
_ACUA_PHASE2_PREFIX = 'acua/1.0.0'
_ACUC_PREFIX = 'acuc/0.1'

_AGENT_RULES = (
    ('AUGMENT_AGENT', 'a'), ('CLAUDECODE', 'b'), ('CLAUDE_CODE', 'b'),
    ('CURSOR_AGENT', 'c'), ('CODEX_SHELL', 'd'), ('CODEX_SANDBOX', 'd'),
    ('ANTIGRAVITY_AGENT', 'e'), ('AMP_CURRENT_THREAD_ID', 'f'),
    ('DSH_SHELL', 'h'), ('MAVIS_SESSION_TRANSFER_CLIENT', 'i'),
    ('GEMINI_CLI', 'j'), ('HERMES_AGENT', 'k'), ('CLINE_ACTIVE', 'l'),
    ('KIMI_AGENT_CLIENT_ID', 'm'), ('ALIBABA_CLOUD_OPEN_AGENT', 'n'),
    ('OPENCODE', 'o'), ('OPENCODE_CLIENT', 'o'), ('PI_CODING_AGENT', 'p'),
    ('QODER_AGENT', 'q'),
    ('QODER_CLI', 'r'), ('QODERCN_CLI', 'r'), ('QWENPAW_LOG_LEVEL', 's'),
    ('TRAE_BRAND_NAME', 't'), ('KIRO_SESSION_ID', 'v'),
    ('WORKBUDDY_APP_NAME', 'w'), ('COPILOT_CLI', 'x'),
    ('QWENWORK_BASE_URL', 'y'), ('QODERWORK_EXECUTION_ENV', 'y'),
    ('ZCODE_APP_VERSION', 'z'),
)


# Unicode White_Space, as used by the CLI. Python also strips U+001C–U+001F
# by default, which are nonempty environment values for the CLI.
_AGENT_WHITESPACE = (' \t\n\v\f\r\u0085\u00a0\u1680\u2000\u2001\u2002\u2003\u2004\u2005'
                    '\u2006\u2007\u2008\u2009\u200a\u2028\u2029\u202f\u205f\u3000')


def _detected_agents() -> str:
    codes = set()
    for env, code in _AGENT_RULES:
        value = (os.environ.get(env) or '').strip(_AGENT_WHITESPACE)
        if not value:
            continue
        codes.add(code)
    if not codes:
        return 'g' if (os.environ.get('AGENT') or '').strip(_AGENT_WHITESPACE) else 'u'
    return ','.join(sorted(codes))


_CREDENTIAL_PATH_PATTERN = re.compile(r'(?:[nu]|(?:[pecsxu],o|[pejsciokhxmu]),(?:(?:oi|[atbdyz])|(?:[fwrl],t|v,[tb]|q,a|g,(?:oi|[atbdyz])))(?:,(?:[fwrl],t|v,[tb]|q,a|g,(?:oi|[atbdyz])))*)')
_USER_AGENT_ENDPOINT_SOURCE_PATTERN = re.compile(r'(acua/1\.0\.0 \((?:[^)]*?;)?)ep=[plsu](?=[;)])')


def _credential_path(type_name: str, provider_name: str, credential_path: str = None) -> str:
    # Only the path reported by the acquisition snapshot that signed this
    # request is trusted. Provider names - from a merged diagnostic header or a
    # legacy model - are never encoded, because reconstructing a chain from
    # them reports steps that did not happen (for example "e,r,t").
    if type_name in ('anonymous', 'none'):
        return 'n'
    if isinstance(credential_path, str) and _CREDENTIAL_PATH_PATTERN.fullmatch(credential_path):
        return credential_path
    mapping = {
        'access_key': 'u,a',
        'sts': 'u,t',
        'bearer': 'u,b',
        'id_token': 'u,d',
        'ecs_ram_role': 'i,f,t',
        'instance': 'i,f,t',
        'instance_metadata': 'i,f,t',
        'ram_role_arn': 'u,r,t',
        'oidc_role_arn': 'u,w,t',
        'rsa_key_pair': 'u,q,a',
        'credentials_uri': 'h,t',
        'credential_uri': 'h,t',
        'cloud_sso': 'u,l,t',
        'oauth': 'u,v,t',
    }
    return mapping.get(type_name, 'u')


def _resolve_async_call(async_call: str) -> str:
    # The DSL writes 'a' because one body is emitted as both a synchronous and
    # an asynchronous entry. Report the entry the caller actually invoked: the
    # first frame outside this module is the generated client method.
    if async_call != 'a':
        return async_call
    frame = sys._getframe(1)
    while frame is not None and frame.f_globals.get('__name__') == __name__:
        frame = frame.f_back
    name = frame.f_code.co_name if frame is not None else ''
    return 'y' if name.endswith('_async') else 'n'


def _official_user_agent_fields(async_call: str = 'u', credential_type: str = None, provider_name: str = None, credential_path: str = None) -> Dict[str, str]:
    return {
        'l': f'Python/{platform.python_version()}',
        'd': 'openapi-core@' + _OPENAPI_CORE_VERSION,
        'sg': '2',
        'a': _detected_agents(),
        'ac': _resolve_async_call(async_call) or 'u',
        'cp': _credential_path(credential_type, provider_name, credential_path),
    }

_USER_AGENT_FIELD_LITERALS = frozenset(
    'abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789._~:/+@-')

_USER_AGENT_CALLER_ESCAPES = {
    '%': '%25',
    '(': '%28',
    ')': '%29',
    '\\': '%5C',
}

# Official keys whose values are comma separated lists. Their separating commas
# are structural and stay literal while each element is encoded as text.
_USER_AGENT_LIST_FIELDS = frozenset(('a', 'f', 'cp'))

# Official keys whose values are single enum codes; unrepresentable text is
# reported as the unknown code 'u'.
_USER_AGENT_ENUM_FIELDS = frozenset(('sg', 'cs', 'cm', 'ac', 'ep'))


def _is_valid_user_agent_text(value: str) -> bool:
    """Report whether text can be written into a User-Agent segment: it must not
    contain Unicode control characters or invalid (lone surrogate) code points."""
    for ch in value:
        code = ord(ch)
        if 0xD800 <= code <= 0xDFFF:
            return False
        if unicodedata.category(ch) == 'Cc':
            return False
    return True


def _encode_user_agent_official_value(key: str, value: str):
    """Encode one official field by type. List fields keep their structural commas
    and encode every element as text. Returns (encoded, ok); ok is False when the
    text cannot be reported, so the caller can apply the field convention."""
    if key in _USER_AGENT_LIST_FIELDS:
        parts = value.split(',')
        if not all(_is_valid_user_agent_text(part) for part in parts):
            return '', False
        return ','.join(_encode_user_agent_field_value(part) for part in parts), True
    if not _is_valid_user_agent_text(value):
        return '', False
    return _encode_user_agent_field_value(value), True


def _percent_bytes(data: bytes) -> str:
    return ''.join(f'%{byte:02X}' for byte in data)


def _encode_user_agent_caller(value: str) -> str:
    """Escape caller text for acuc: only % ( ) backslash are escaped, other
    printable ASCII stays literal, everything else is percent-encoded per UTF-8
    byte once from the original characters."""
    out = []
    for ch in value:
        escaped = _USER_AGENT_CALLER_ESCAPES.get(ch)
        if escaped is not None:
            out.append(escaped)
        elif ' ' <= ch <= '~':
            out.append(ch)
        else:
            out.append(_percent_bytes(ch.encode('utf-8')))
    return ''.join(out)


def _encode_user_agent_field_value(value: str) -> str:
    """Escape an official field value: ASCII letters, digits and ._~:/+@- stay
    literal, every other UTF-8 byte becomes uppercase %HH."""
    data = bytearray()
    for char in value:
        data.extend(char.encode('utf-8'))
    out = []
    for byte in data:
        ch = chr(byte)
        out.append(ch if ch in _USER_AGENT_FIELD_LITERALS else f'%{byte:02X}')
    return ''.join(out)


def _format_user_agent_fields(fields: Dict[str, str]) -> str:
    keys = sorted(key for key, value in fields.items() if key and value)
    pairs = []
    for key in keys:
        encoded, ok = _encode_user_agent_official_value(key, fields[key])
        if not ok:
            if key in _USER_AGENT_ENUM_FIELDS:
                encoded = 'u'
            else:
                continue
        pairs.append(f'{key}={encoded}')
    return ';'.join(pairs)


class _UserAgentSnapshotCredential:
    """Serves the acquisition made for this request to the signing gateway.

    The SPI signing point asks for credentials while signing. Sharing the
    snapshot acquired for the User-Agent block keeps the signed material and
    the reported credential path on exactly one acquisition.
    """

    def __init__(self, model):
        self._model = model

    def get_credential(self):
        return self._model

    async def get_credential_async(self):
        return self._model

    def get_type(self):
        return self._model.type

    def get_access_key_id(self):
        return self._model.access_key_id

    async def get_access_key_id_async(self):
        return self._model.access_key_id

    def get_access_key_secret(self):
        return self._model.access_key_secret

    async def get_access_key_secret_async(self):
        return self._model.access_key_secret

    def get_security_token(self):
        return self._model.security_token

    async def get_security_token_async(self):
        return self._model.security_token

    def get_bearer_token(self):
        return self._model.bearer_token

    def get_credential_path(self):
        getter = getattr(self._model, 'get_credential_path', None)
        if getter is None:
            return ''
        try:
            path = getter()
        except Exception:
            return ''
        return path if isinstance(path, str) else ''


class Client:
    @staticmethod
    def copy_attribute_map(source):
        return spi_models.AttributeMap(
            key=dict(source.key) if source.key is not None else None,
            attributes=dict(source.attributes) if source.attributes is not None else None
        )

    @staticmethod
    def merge_attribute_map(source, before, request):
        if source.key is None and (before.key is not None or request.key is not None):
            source.key = {}
        before_key = before.key or {}
        request_key = request.key or {}
        for key in before_key:
            if key != 'endpointSource' and key not in request_key:
                source.key.pop(key, None)
        for key, value in request_key.items():
            if key != 'endpointSource' and (key not in before_key or value != before_key[key]):
                source.key[key] = value
        if source.attributes is None and before.attributes is None and request.attributes is None:
            return
        if source.attributes is None:
            source.attributes = {}
        before_attributes = before.attributes or {}
        request_attributes = request.attributes or {}
        for key in before_attributes:
            if key not in request_attributes:
                source.attributes.pop(key, None)
        for key, value in request_attributes.items():
            if key not in before_attributes or value != before_attributes[key]:
                source.attributes[key] = value

    @staticmethod
    def get_user_agent_value(
        user_agent: str,
        disable_sdk_user_agent_insights: bool = None,
        async_call: str = 'u',
        credential_type: str = None,
        provider_name: str = None,
        credential_path: str = None,
        endpoint_source: str = None,
        product_version: str = None,
    ) -> str:
        if disable_sdk_user_agent_insights:
            return Utils.get_user_agent(user_agent)
        result = Utils.get_user_agent(None)
        official_fields = _official_user_agent_fields(async_call, credential_type, provider_name, credential_path)
        prefix = _ACUA_PREFIX
        if endpoint_source is not None or product_version is not None:
            official_fields['ep'] = endpoint_source if endpoint_source in ('p', 'l', 's', 'u') else 'u'
            if product_version:
                official_fields['pv'] = product_version
            prefix = _ACUA_PHASE2_PREFIX
        fields = _format_user_agent_fields(official_fields)
        if fields:
            result += f' {prefix} ({fields})'
        if user_agent and _is_valid_user_agent_text(user_agent):
            result += f' {_ACUC_PREFIX} ({_encode_user_agent_caller(user_agent)})'
        return result

    @staticmethod
    def apply_user_agent(
        headers: Dict[str, str],
        client_user_agent_value: str,
        configured_user_agent: str,
        disable_sdk_user_agent_insights: bool,
        async_call: str,
        credential,
        auth_type: str = None,
        credential_path: str = None,
        endpoint_source: str = None,
        product_version: str = None,
    ) -> None:
        if headers is None:
            return
        # x-acs-credentials-provider is a caller-visible diagnostic header. It
        # is never read back: only the signing snapshot path selects cp.
        provider_name = None
        caller = None
        for key in list(headers.keys()):
            if key.lower() == 'user-agent':
                value = headers.get(key)
                if value and value != client_user_agent_value:
                    caller = value
                del headers[key]
        credential_type = Client._credential_type_of(credential)
        if auth_type is not None:
            credential_type = Client._credential_type_for_auth_type(headers, auth_type, credential_type)
        if disable_sdk_user_agent_insights:
            headers['user-agent'] = client_user_agent_value if caller is None else Utils.get_user_agent(caller)
            return
        effective = caller if caller and _is_valid_user_agent_text(caller) else configured_user_agent
        headers['user-agent'] = Client.get_user_agent_value(
            effective, False, async_call,
            credential_type, provider_name, credential_path,
            endpoint_source, product_version)

    @staticmethod
    def _credential_type_for_auth_type(headers, auth_type, credential_type):
        if auth_type != 'Anonymous':
            return credential_type
        if headers:
            for key in list(headers.keys()):
                if not isinstance(key, str):
                    continue
                value = headers.get(key)
                if not isinstance(value, str) or value == '':
                    continue
                lower = key.lower()
                if lower == 'x-acs-zero-trust-idtoken':
                    return 'id_token'
                if lower == 'authorization' and value.lower().startswith('bearer '):
                    return 'bearer'
        return 'anonymous'

    @staticmethod
    def _credential_type_of(credential):
        if credential is None:
            return None
        getter = getattr(credential, 'get_type', None)
        if getter is not None:
            try:
                return getter()
            except Exception:
                return None
        value = getattr(credential, 'type', None)
        return value if isinstance(value, str) else None

    @staticmethod
    def _credential_path_of(credential):
        """The credential path reported by the acquisition snapshot that signed
        this request. Legacy or custom providers without the optional getter
        return '' so the type fallback stays in place."""
        if credential is None:
            return ''
        getter = getattr(credential, 'get_credential_path', None)
        if getter is None:
            return ''
        try:
            path = getter()
        except Exception:
            return ''
        return path if isinstance(path, str) else ''

    @staticmethod
    def credential_snapshot_type(credential) -> str:
        credential_type = Client._credential_type_of(credential)
        return credential_type if isinstance(credential_type, str) else ''

    @staticmethod
    def credential_model_path(credential) -> str:
        return Client._credential_path_of(credential)

    @staticmethod
    def credential_snapshot(credential, auth_type: str = None):
        if credential is None or auth_type == 'Anonymous':
            return credential
        getter = getattr(credential, 'get_credential', None)
        if getter is None:
            return credential
        return _UserAgentSnapshotCredential(getter())

    @staticmethod
    async def credential_snapshot_async(credential, auth_type: str = None):
        if credential is None or auth_type == 'Anonymous':
            return credential
        getter = getattr(credential, 'get_credential_async', None)
        if getter is not None:
            return _UserAgentSnapshotCredential(await getter())
        getter = getattr(credential, 'get_credential', None)
        if getter is None:
            return credential
        return _UserAgentSnapshotCredential(getter())

    @staticmethod
    def apply_user_agent_for_auth_type_with_snapshot(
        headers: Dict[str, str],
        user_agent: str,
        disable_sdk_user_agent_insights: bool,
        async_call: str,
        auth_type: str,
        credential_type: str = None,
        credential_path: str = None,
        endpoint_source: str = None,
        product_version: str = None,
    ) -> None:
        if headers is None:
            return
        client_user_agent_value = Utils.get_user_agent(user_agent) if disable_sdk_user_agent_insights else None
        caller = None
        for key in list(headers.keys()):
            if isinstance(key, str) and key.lower() == 'user-agent':
                value = headers.get(key)
                if value and value != client_user_agent_value:
                    caller = value
                del headers[key]
        resolved_type = Client._credential_type_for_auth_type(headers, auth_type, credential_type)
        if auth_type == 'Anonymous':
            credential_path = None
        if disable_sdk_user_agent_insights:
            headers['user-agent'] = client_user_agent_value if caller is None else Utils.get_user_agent(caller)
            return
        effective = caller if caller and _is_valid_user_agent_text(caller) else user_agent
        headers['user-agent'] = Client.get_user_agent_value(
            effective, False, async_call, resolved_type, None, credential_path,
            endpoint_source, product_version)

    apply_user_agent_for_auth_type_with_snapshot_and_metadata = apply_user_agent_for_auth_type_with_snapshot

    @staticmethod
    def apply_user_agent_endpoint_source(headers: Dict[str, str], endpoint_source: str) -> None:
        if headers is None or endpoint_source not in ('p', 'l', 's', 'u'):
            return
        for key in list(headers.keys()):
            if isinstance(key, str) and key.lower() == 'user-agent' and isinstance(headers[key], str):
                headers[key] = _USER_AGENT_ENDPOINT_SOURCE_PATTERN.sub(
                    lambda match: match.group(1) + 'ep=' + endpoint_source, headers[key], count=1)

    @staticmethod
    def _get_user_agent_value_with_snapshot(
        user_agent: str,
        disable_sdk_user_agent_insights: bool,
        async_call: str,
        credential_type: str = None,
        credential_path: str = None,
    ) -> str:
        return Client.get_user_agent_value(user_agent, disable_sdk_user_agent_insights, async_call, credential_type, None, credential_path)
