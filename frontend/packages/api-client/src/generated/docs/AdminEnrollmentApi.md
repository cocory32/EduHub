# AdminEnrollmentApi

All URIs are relative to *http://localhost:8080*

|Method | HTTP request | Description|
|------------- | ------------- | -------------|
|[**complete**](#complete) | **POST** /api/v1/admin/sessions/{sessionId}/completions | 수료 처리|
|[**roster**](#roster) | **GET** /api/v1/admin/sessions/{sessionId}/roster | 회차 명단|

# **complete**
> CompletionResult complete(completionRequest)

회차 시작일 당일부터 확정 신청을 수료 처리한다. 처리할 수 없는 사원은 사유와 함께 failed로 돌려주고 나머지만 처리한다

### Example

```typescript
import {
    AdminEnrollmentApi,
    Configuration,
    CompletionRequest
} from './api';

const configuration = new Configuration();
const apiInstance = new AdminEnrollmentApi(configuration);

let sessionId: number; // (default to undefined)
let completionRequest: CompletionRequest; //

const { status, data } = await apiInstance.complete(
    sessionId,
    completionRequest
);
```

### Parameters

|Name | Type | Description  | Notes|
|------------- | ------------- | ------------- | -------------|
| **completionRequest** | **CompletionRequest**|  | |
| **sessionId** | [**number**] |  | defaults to undefined|


### Return type

**CompletionResult**

### Authorization

[bearerAuth](../README.md#bearerAuth)

### HTTP request headers

 - **Content-Type**: application/json
 - **Accept**: */*


### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
|**400** | employeeIds가 비었거나 null 항목이 있음 |  -  |
|**200** | 처리 결과(일부 실패 포함) |  -  |
|**401** | 토큰이 없거나 유효하지 않음 |  -  |
|**403** | 관리자가 아님 |  -  |
|**404** | 회차가 없음 |  -  |
|**409** | 회차 시작일 전 |  -  |

[[Back to top]](#) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to Model list]](../README.md#documentation-for-models) [[Back to README]](../README.md)

# **roster**
> RosterResponse roster()

확정자(수료 포함)와 대기자(대기 순번 순)를 사번·이름과 함께 돌려준다

### Example

```typescript
import {
    AdminEnrollmentApi,
    Configuration
} from './api';

const configuration = new Configuration();
const apiInstance = new AdminEnrollmentApi(configuration);

let sessionId: number; // (default to undefined)

const { status, data } = await apiInstance.roster(
    sessionId
);
```

### Parameters

|Name | Type | Description  | Notes|
|------------- | ------------- | ------------- | -------------|
| **sessionId** | [**number**] |  | defaults to undefined|


### Return type

**RosterResponse**

### Authorization

[bearerAuth](../README.md#bearerAuth)

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: */*


### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
|**400** | Bad Request |  -  |
|**200** | 조회 성공 |  -  |
|**401** | 토큰이 없거나 유효하지 않음 |  -  |
|**403** | 관리자가 아님 |  -  |
|**404** | 회차가 없음 |  -  |

[[Back to top]](#) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to Model list]](../README.md#documentation-for-models) [[Back to README]](../README.md)

