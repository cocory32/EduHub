# EnrollmentApi

All URIs are relative to *http://localhost:8080*

|Method | HTTP request | Description|
|------------- | ------------- | -------------|
|[**cancel**](#cancel) | **POST** /api/v1/enrollments/{id}/cancel | 신청 취소|
|[**enroll**](#enroll) | **POST** /api/v1/sessions/{sessionId}/enrollments | 수강 신청|
|[**getEnrollment**](#getenrollment) | **GET** /api/v1/enrollments/{id} | 신청 조회|
|[**getMyEnrollments**](#getmyenrollments) | **GET** /api/v1/me/enrollments | 내 신청 내역|

# **cancel**
> EnrollmentResponse cancel()

회차 시작 1일 전까지 취소할 수 있다. 확정 신청을 취소하면 대기 1순위가 자동으로 확정된다

### Example

```typescript
import {
    EnrollmentApi,
    Configuration
} from './api';

const configuration = new Configuration();
const apiInstance = new EnrollmentApi(configuration);

let id: number; // (default to undefined)

const { status, data } = await apiInstance.cancel(
    id
);
```

### Parameters

|Name | Type | Description  | Notes|
|------------- | ------------- | ------------- | -------------|
| **id** | [**number**] |  | defaults to undefined|


### Return type

**EnrollmentResponse**

### Authorization

[bearerAuth](../README.md#bearerAuth)

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: */*


### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
|**400** | Bad Request |  -  |
|**200** | 취소됨 |  -  |
|**401** | 토큰이 없거나 유효하지 않음 |  -  |
|**404** | 신청이 없거나 본인 신청이 아님 |  -  |
|**409** | 취소 기한 지남, 이미 취소·수료된 신청 |  -  |

[[Back to top]](#) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to Model list]](../README.md#documentation-for-models) [[Back to README]](../README.md)

# **enroll**
> EnrollmentResponse enroll()

자리가 있으면 CONFIRMED, 정원이 찼으면 WAITING과 대기 순번을 돌려준다. 대기는 정원의 50%까지 받는다

### Example

```typescript
import {
    EnrollmentApi,
    Configuration
} from './api';

const configuration = new Configuration();
const apiInstance = new EnrollmentApi(configuration);

let sessionId: number; // (default to undefined)

const { status, data } = await apiInstance.enroll(
    sessionId
);
```

### Parameters

|Name | Type | Description  | Notes|
|------------- | ------------- | ------------- | -------------|
| **sessionId** | [**number**] |  | defaults to undefined|


### Return type

**EnrollmentResponse**

### Authorization

[bearerAuth](../README.md#bearerAuth)

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: */*


### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
|**400** | Bad Request |  -  |
|**201** | 신청됨(확정 또는 대기) |  -  |
|**401** | 토큰이 없거나 유효하지 않음 |  -  |
|**404** | 회차가 없음 |  -  |
|**409** | 중복 신청, 종료된 회차, 대기 인원 초과 |  -  |

[[Back to top]](#) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to Model list]](../README.md#documentation-for-models) [[Back to README]](../README.md)

# **getEnrollment**
> EnrollmentResponse getEnrollment()

본인 신청의 상태와 현재 대기 순번을 조회한다

### Example

```typescript
import {
    EnrollmentApi,
    Configuration
} from './api';

const configuration = new Configuration();
const apiInstance = new EnrollmentApi(configuration);

let id: number; // (default to undefined)

const { status, data } = await apiInstance.getEnrollment(
    id
);
```

### Parameters

|Name | Type | Description  | Notes|
|------------- | ------------- | ------------- | -------------|
| **id** | [**number**] |  | defaults to undefined|


### Return type

**EnrollmentResponse**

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
|**404** | 신청이 없거나 본인 신청이 아님 |  -  |

[[Back to top]](#) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to Model list]](../README.md#documentation-for-models) [[Back to README]](../README.md)

# **getMyEnrollments**
> Array<MyEnrollmentResponse> getMyEnrollments()

로그인한 사원의 신청을 최근 신청순으로 돌려준다. status를 주면 그 상태만, 생략하면 전체. 대기 상태면 대기 순번을 포함한다

### Example

```typescript
import {
    EnrollmentApi,
    Configuration
} from './api';

const configuration = new Configuration();
const apiInstance = new EnrollmentApi(configuration);

let status: 'CONFIRMED' | 'WAITING' | 'CANCELED' | 'COMPLETED'; // (optional) (default to undefined)

const { status, data } = await apiInstance.getMyEnrollments(
    status
);
```

### Parameters

|Name | Type | Description  | Notes|
|------------- | ------------- | ------------- | -------------|
| **status** | [**&#39;CONFIRMED&#39; | &#39;WAITING&#39; | &#39;CANCELED&#39; | &#39;COMPLETED&#39;**]**Array<&#39;CONFIRMED&#39; &#124; &#39;WAITING&#39; &#124; &#39;CANCELED&#39; &#124; &#39;COMPLETED&#39;>** |  | (optional) defaults to undefined|


### Return type

**Array<MyEnrollmentResponse>**

### Authorization

[bearerAuth](../README.md#bearerAuth)

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: */*


### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
|**400** | status가 CONFIRMED, WAITING, CANCELED, COMPLETED 중 하나가 아님 |  -  |
|**200** | 조회 성공 |  -  |
|**401** | 토큰이 없거나 유효하지 않음 |  -  |

[[Back to top]](#) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to Model list]](../README.md#documentation-for-models) [[Back to README]](../README.md)

