# RosterResponse


## Properties

Name | Type | Description | Notes
------------ | ------------- | ------------- | -------------
**sessionId** | **number** |  | [optional] [default to undefined]
**courseTitle** | **string** |  | [optional] [default to undefined]
**startDate** | **string** |  | [optional] [default to undefined]
**capacity** | **number** |  | [optional] [default to undefined]
**confirmed** | [**Array&lt;RosterEntryResponse&gt;**](RosterEntryResponse.md) |  | [optional] [default to undefined]
**waiting** | [**Array&lt;RosterEntryResponse&gt;**](RosterEntryResponse.md) |  | [optional] [default to undefined]

## Example

```typescript
import { RosterResponse } from './api';

const instance: RosterResponse = {
    sessionId,
    courseTitle,
    startDate,
    capacity,
    confirmed,
    waiting,
};
```

[[Back to Model list]](../README.md#documentation-for-models) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to README]](../README.md)
