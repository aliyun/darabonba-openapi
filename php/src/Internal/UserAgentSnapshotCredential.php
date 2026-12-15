<?php

namespace Darabonba\OpenApi\Internal;

/**
 * @internal
 * Serves the acquisition made for this request to the signing gateway.
 */
class UserAgentSnapshotCredential
{
    private $snapshot;

    public function __construct($snapshot)
    {
        $this->snapshot = $snapshot;
    }

    public function getCredential()
    {
        return $this->snapshot;
    }

    public function getType()
    {
        return $this->snapshot->type;
    }

    public function getAccessKeyId()
    {
        return $this->snapshot->accessKeyId;
    }

    public function getAccessKeySecret()
    {
        return $this->snapshot->accessKeySecret;
    }

    public function getSecurityToken()
    {
        return $this->snapshot->securityToken;
    }

    public function getBearerToken()
    {
        return $this->snapshot->bearerToken;
    }
}
