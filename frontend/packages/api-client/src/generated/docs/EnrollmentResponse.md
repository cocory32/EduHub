# EnrollmentResponse


## Properties

Name | Type | Description | Notes
------------ | ------------- | ------------- | -------------
**id** | **number** |  | [optional] [default to undefined]
**sessionId** | **number** |  | [optional] [default to undefined]
**status** | **string** | CONFIRMED, WAITING, CANCELED, COMPLETED | [optional] [default to undefined]
**waitingNumber** | **number** | 대기 순번(1부터). 대기 상태가 아니면 null | [optional] [default to undefined]

## Example

```typescript
import { EnrollmentResponse } from './api';

const instance: EnrollmentResponse = {
    id,
    sessionId,
    status,
    waitingNumber,
};
```

[[Back to Model list]](../README.md#documentation-for-models) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to README]](../README.md)
