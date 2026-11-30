# CourseApi

All URIs are relative to *http://localhost:8080*

|Method | HTTP request | Description|
|------------- | ------------- | -------------|
|[**addSession**](#addsession) | **POST** /api/v1/courses/{id}/sessions | 회차 추가|
|[**closeCourse**](#closecourse) | **POST** /api/v1/courses/{id}/close | 과정 종료|
|[**createCourse**](#createcourse) | **POST** /api/v1/courses | 과정 등록|
|[**getCourse**](#getcourse) | **GET** /api/v1/courses/{id} | 과정 상세 조회|
|[**getCourses**](#getcourses) | **GET** /api/v1/courses | 과정 목록 조회|
|[**updateCourse**](#updatecourse) | **PUT** /api/v1/courses/{id} | 과정 수정|

# **addSession**
> SessionResponse addSession(sessionRequest)

정원은 1 이상. 종료된 과정에는 추가할 수 없다 (409)

### Example

```typescript
import {
    CourseApi,
    Configuration,
    SessionRequest
} from './api';

const configuration = new Configuration();
const apiInstance = new CourseApi(configuration);

let id: number; // (default to undefined)
let sessionRequest: SessionRequest; //

const { status, data } = await apiInstance.addSession(
    id,
    sessionRequest
);
```

### Parameters

|Name | Type | Description  | Notes|
|------------- | ------------- | ------------- | -------------|
| **sessionRequest** | **SessionRequest**|  | |
| **id** | [**number**] |  | defaults to undefined|


### Return type

**SessionResponse**

### Authorization

[bearerAuth](../README.md#bearerAuth)

### HTTP request headers

 - **Content-Type**: application/json
 - **Accept**: */*


### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
|**400** | Bad Request |  -  |
|**201** | 추가됨 |  -  |
|**409** | 종료된 과정 |  -  |
|**401** | UNAUTHENTICATED |  -  |
|**403** | FORBIDDEN |  -  |

[[Back to top]](#) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to Model list]](../README.md#documentation-for-models) [[Back to README]](../README.md)

# **closeCourse**
> CourseDetailResponse closeCourse()


### Example

```typescript
import {
    CourseApi,
    Configuration
} from './api';

const configuration = new Configuration();
const apiInstance = new CourseApi(configuration);

let id: number; // (default to undefined)

const { status, data } = await apiInstance.closeCourse(
    id
);
```

### Parameters

|Name | Type | Description  | Notes|
|------------- | ------------- | ------------- | -------------|
| **id** | [**number**] |  | defaults to undefined|


### Return type

**CourseDetailResponse**

### Authorization

[bearerAuth](../README.md#bearerAuth)

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: */*


### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
|**400** | Bad Request |  -  |
|**200** | 종료됨 |  -  |
|**404** | 과정이 없음 |  -  |
|**401** | UNAUTHENTICATED |  -  |
|**403** | FORBIDDEN |  -  |

[[Back to top]](#) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to Model list]](../README.md#documentation-for-models) [[Back to README]](../README.md)

# **createCourse**
> CourseDetailResponse createCourse(courseRequest)


### Example

```typescript
import {
    CourseApi,
    Configuration,
    CourseRequest
} from './api';

const configuration = new Configuration();
const apiInstance = new CourseApi(configuration);

let courseRequest: CourseRequest; //

const { status, data } = await apiInstance.createCourse(
    courseRequest
);
```

### Parameters

|Name | Type | Description  | Notes|
|------------- | ------------- | ------------- | -------------|
| **courseRequest** | **CourseRequest**|  | |


### Return type

**CourseDetailResponse**

### Authorization

[bearerAuth](../README.md#bearerAuth)

### HTTP request headers

 - **Content-Type**: application/json
 - **Accept**: */*


### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
|**400** | 입력값 오류 |  -  |
|**201** | 등록됨 |  -  |
|**401** | UNAUTHENTICATED |  -  |
|**403** | FORBIDDEN |  -  |

[[Back to top]](#) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to Model list]](../README.md#documentation-for-models) [[Back to README]](../README.md)

# **getCourse**
> CourseDetailResponse getCourse()

과정 정보와 회차 목록(일정, 장소, 정원, 남은 자리)을 조회한다

### Example

```typescript
import {
    CourseApi,
    Configuration
} from './api';

const configuration = new Configuration();
const apiInstance = new CourseApi(configuration);

let id: number; // (default to undefined)

const { status, data } = await apiInstance.getCourse(
    id
);
```

### Parameters

|Name | Type | Description  | Notes|
|------------- | ------------- | ------------- | -------------|
| **id** | [**number**] |  | defaults to undefined|


### Return type

**CourseDetailResponse**

### Authorization

No authorization required

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: */*


### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
|**400** | Bad Request |  -  |
|**200** | 조회 성공 |  -  |
|**404** | 과정이 없음 |  -  |

[[Back to top]](#) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to Model list]](../README.md#documentation-for-models) [[Back to README]](../README.md)

# **getCourses**
> PageResponseCourseSummaryResponse getCourses()

제목·분류로 검색하고 페이지 단위로 조회한다 (page는 0부터)

### Example

```typescript
import {
    CourseApi,
    Configuration
} from './api';

const configuration = new Configuration();
const apiInstance = new CourseApi(configuration);

let keyword: string; // (optional) (default to undefined)
let category: string; // (optional) (default to undefined)
let page: number; //Zero-based page index (0..N) (optional) (default to 0)
let size: number; //The size of the page to be returned (optional) (default to 10)
let sort: Array<string>; //Sorting criteria in the format: property,(asc|desc). Default sort order is ascending. Multiple sort criteria are supported. (optional) (default to undefined)

const { status, data } = await apiInstance.getCourses(
    keyword,
    category,
    page,
    size,
    sort
);
```

### Parameters

|Name | Type | Description  | Notes|
|------------- | ------------- | ------------- | -------------|
| **keyword** | [**string**] |  | (optional) defaults to undefined|
| **category** | [**string**] |  | (optional) defaults to undefined|
| **page** | [**number**] | Zero-based page index (0..N) | (optional) defaults to 0|
| **size** | [**number**] | The size of the page to be returned | (optional) defaults to 10|
| **sort** | **Array&lt;string&gt;** | Sorting criteria in the format: property,(asc|desc). Default sort order is ascending. Multiple sort criteria are supported. | (optional) defaults to undefined|


### Return type

**PageResponseCourseSummaryResponse**

### Authorization

No authorization required

### HTTP request headers

 - **Content-Type**: Not defined
 - **Accept**: */*


### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
|**400** | Bad Request |  -  |
|**200** | OK |  -  |

[[Back to top]](#) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to Model list]](../README.md#documentation-for-models) [[Back to README]](../README.md)

# **updateCourse**
> CourseDetailResponse updateCourse(courseRequest)

종료된 과정은 수정할 수 없다 (409)

### Example

```typescript
import {
    CourseApi,
    Configuration,
    CourseRequest
} from './api';

const configuration = new Configuration();
const apiInstance = new CourseApi(configuration);

let id: number; // (default to undefined)
let courseRequest: CourseRequest; //

const { status, data } = await apiInstance.updateCourse(
    id,
    courseRequest
);
```

### Parameters

|Name | Type | Description  | Notes|
|------------- | ------------- | ------------- | -------------|
| **courseRequest** | **CourseRequest**|  | |
| **id** | [**number**] |  | defaults to undefined|


### Return type

**CourseDetailResponse**

### Authorization

[bearerAuth](../README.md#bearerAuth)

### HTTP request headers

 - **Content-Type**: application/json
 - **Accept**: */*


### HTTP response details
| Status code | Description | Response headers |
|-------------|-------------|------------------|
|**400** | Bad Request |  -  |
|**200** | 수정됨 |  -  |
|**404** | 과정이 없음 |  -  |
|**409** | 종료된 과정 |  -  |
|**401** | UNAUTHENTICATED |  -  |
|**403** | FORBIDDEN |  -  |

[[Back to top]](#) [[Back to API list]](../README.md#documentation-for-api-endpoints) [[Back to Model list]](../README.md#documentation-for-models) [[Back to README]](../README.md)

