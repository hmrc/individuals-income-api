/*
 * Copyright 2023 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package it.uk.gov.hmrc.individualsincomeapi.connectors

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.MappingBuilder
import com.github.tomakehurst.wiremock.client.WireMock.*
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.*
import org.scalatest.BeforeAndAfterEach
import org.scalatest.matchers.must.Matchers.mustBe
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import org.scalatestplus.mockito.MockitoSugar
import play.api.Application
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.json.Json
import play.api.mvc.{AnyContentAsEmpty, RequestHeader}
import play.api.test.FakeRequest
import uk.gov.hmrc.domain.Nino
import uk.gov.hmrc.http.client.HttpClientV2
import uk.gov.hmrc.http.{HeaderCarrier, HeaderNames, UpstreamErrorResponse}
import uk.gov.hmrc.individualsincomeapi.connector.IntegrationPlatformConnector
import uk.gov.hmrc.individualsincomeapi.domain.*
import uk.gov.hmrc.individualsincomeapi.domain.des.*
import uk.gov.hmrc.play.bootstrap.config.ServicesConfig
import unit.uk.gov.hmrc.individualsincomeapi.util.{TestDates, TestModels}
import utils.TestSupport

import scala.concurrent.ExecutionContext
import scala.concurrent.ExecutionContext.Implicits.global

trait IntegrationPlatformConnectorSpec
    extends AnyWordSpec with Matchers with BeforeAndAfterEach with MockitoSugar with TestDates with TestSupport
    with TestModels {

  lazy val servicesConfig: ServicesConfig = fakeApplication().injector.instanceOf[ServicesConfig]
  lazy val httpClientV2: HttpClientV2 = fakeApplication().injector.instanceOf[HttpClientV2]

  val stubPort: Int = sys.env.getOrElse("WIREMOCK", "11122").toInt
  val stubHost = "localhost"
  val wireMockServer = new WireMockServer(wireMockConfig().port(stubPort))

  def ipName: String

  def fakeApplication(): Application

  def createIpConnector(): IntegrationPlatformConnector

  def stubEmpHeaders(mappingBuilder: MappingBuilder): MappingBuilder
  def stubSAIHeaders(mappingBuilder: MappingBuilder): MappingBuilder

  def externalServices: Seq[String] = Seq.empty

  def fetchSAI(connector: IntegrationPlatformConnector, nino: Nino, interval: TaxYearInterval)(implicit
    request: RequestHeader,
    ec: ExecutionContext
  ): Seq[IpSAIncome]

  override def beforeEach(): Unit = {
    wireMockServer.start()
    configureFor(stubHost, stubPort)
  }

  override def afterEach(): Unit =
    wireMockServer.stop()

  trait Setup {
    implicit val hc: HeaderCarrier = HeaderCarrier()
    given rqh: RequestHeader = FakeRequest()

    def underTest: IntegrationPlatformConnector = createIpConnector()
  }

  "fetchEmployments" should {
    val nino = Nino("NA000799C")
    val fromDate = "2016-01-01"
    val toDate = "2017-03-01"
    val interval = toInterval(fromDate, toDate)

    "return the employments" in new Setup {
      stubFor(
        stubEmpHeaders(
          get(urlPathMatching(s"/individuals/nino/$nino/employments/income"))
            .withQueryParam("from", equalTo(fromDate))
            .withQueryParam("to", equalTo(toDate))
            .willReturn(
              aResponse()
                .withStatus(200)
                .withBody(Json.toJson(IpEmployments(Seq(ipEmployment))).toString)
            )
        )
      )

      val result: Seq[IpEmployment] = await(underTest.fetchEmployments(nino, interval))
      result shouldBe Seq(ipEmployment)
    }

    "return an empty list when there is no employments" in new Setup {
      stubFor(
        get(urlPathMatching(s"/individuals/nino/$nino/employments/income"))
          .withQueryParam("from", equalTo("2016-01-01"))
          .withQueryParam("to", equalTo("2017-03-01"))
          .willReturn(aResponse().withStatus(404))
      )

      val result: Seq[IpEmployment] = await(underTest.fetchEmployments(nino, interval))
      result shouldBe Seq.empty
    }

    s"fail when $ipName returns an error" in new Setup {
      stubFor(
        get(urlPathMatching(s"/individuals/nino/$nino/employments/income"))
          .willReturn(aResponse().withStatus(500))
      )

      intercept[UpstreamErrorResponse] {
        await(underTest.fetchEmployments(nino, interval))
      }

    }

  }

  "fetchSelfAssessmentIncome" should {
    val nino = Nino("NA000799C")
    val startYear = "2016"
    val endYear = "2017"
    val interval = TaxYearInterval(TaxYear("2015-16"), TaxYear("2016-17"))

    "return the self-assessment returns" in new Setup {

      stubFor(
        stubSAIHeaders(
          get(urlPathMatching(s"/individuals/nino/$nino/self-assessment/income"))
            .withQueryParam("startYear", equalTo(startYear))
            .withQueryParam("endYear", equalTo(endYear))
            .willReturn(
              aResponse()
                .withStatus(200)
                .withBody(Json.toJson(Seq(ipSAIncome)).toString)
            )
        )
      )

      val result: Seq[IpSAIncome] = fetchSAI(underTest, nino, interval)
      result shouldBe Seq(ipSAIncome)
    }

    "return an empty list when there is no self-assessment returns" in new Setup {
      stubFor(
        get(urlPathMatching(s"/individuals/nino/$nino/self-assessment/income"))
          .withQueryParam("startYear", equalTo(startYear))
          .withQueryParam("endYear", equalTo(endYear))
          .willReturn(aResponse().withStatus(404))
      )

      val result: Seq[IpSAIncome] = await(underTest.fetchSelfAssessmentIncome(nino, interval))
      result shouldBe Seq.empty
    }

    s"fail when $ipName returns an error" in new Setup {
      stubFor(
        get(urlPathMatching(s"/individuals/nino/$nino/self-assessment/income"))
          .willReturn(aResponse().withStatus(500))
      )

      intercept[UpstreamErrorResponse] {
        await(underTest.fetchSelfAssessmentIncome(nino, interval))
      }
    }
  }
}

class DesConnectorSpec extends IntegrationPlatformConnectorSpec {

  val ipName = "DES"

  val desAuthorizationToken = "DES_TOKEN"
  val desEnvironment = "DES_ENVIRONMENT"
  val originatorId = "CLIENT_ID"

  override def fakeApplication(): Application =
    new GuiceApplicationBuilder()
      .bindings(bindModules*)
      .configure(
        "microservice.services.des.host"                -> "127.0.0.1",
        "microservice.services.des.port"                -> "11122",
        "microservice.services.des.authorization-token" -> desAuthorizationToken,
        "microservice.services.des.environment"         -> desEnvironment,
        "feature-toggle.hip.api-6077"                   -> false
      )
      .build()

  def createIpConnector(): IntegrationPlatformConnector =
    fakeApplication().injector.instanceOf[IntegrationPlatformConnector]

  override def stubEmpHeaders(mappingBuilder: MappingBuilder): MappingBuilder =
    mappingBuilder
      .withHeader(HeaderNames.authorisation, equalTo(s"Bearer $desAuthorizationToken"))
      .withHeader("Environment", equalTo(desEnvironment))

  override def stubSAIHeaders(mappingBuilder: MappingBuilder): MappingBuilder =
    stubEmpHeaders(mappingBuilder)
      .withHeader("OriginatorId", equalTo(s"MDTP_CLIENTID=$originatorId"))

  def fetchSAI(
    connector: IntegrationPlatformConnector,
    nino: Nino,
    interval: TaxYearInterval
  )(implicit request: RequestHeader, ec: ExecutionContext): Seq[IpSAIncome] = {
    implicit val hc: HeaderCarrier = HeaderCarrier().withExtraHeaders("X-Client-ID" -> "CLIENT_ID")
    await(connector.fetchSelfAssessmentIncome(nino, interval))
  }

  "IntegrationPlatformConnector when extracting X-Correlation-Id" should {

    "extractCorrelationId return header when CorrelationId is present" in new Setup {
      val request: FakeRequest[AnyContentAsEmpty.type] =
        FakeRequest().withHeaders("X-Correlation-ID" -> "188e9400-b636-4a3b-80ba-230a8c72b92a")
      val result: Seq[(String, String)] = underTest.extractCorrelationId(request)
      result mustBe Seq("X-Correlation-ID" -> "188e9400-b636-4a3b-80ba-230a8c72b92a")
    }

    "extractCorrelationId return empty Seq when CorrelationId is missing" in new Setup {
      val request = FakeRequest()
      val result: Seq[(String, String)] = underTest.extractCorrelationId(request)
      result mustBe Seq.empty
    }
  }

}

class HipConnectorSpec extends IntegrationPlatformConnectorSpec {
  val ipName = "HIP"

  override def fakeApplication(): Application =
    new GuiceApplicationBuilder()
      .bindings(bindModules*)
      .configure(
        "microservice.services.hip.host" -> "127.0.0.1",
        "microservice.services.hip.port" -> "11122",
        "feature-toggle.hip.api-6077"    -> true
      )
      .build()

  override def createIpConnector(): IntegrationPlatformConnector =
    new IntegrationPlatformConnector(servicesConfig, httpClientV2) {
      override def setHeaders(): Seq[(String, String)] =
        Seq(
          "Authorization"         -> s"Basic $hipAuthToken",
          "Content-Type"          -> "application/json",
          "X-Receipt-Date"        -> hipXReceipt,
          "X-Transmitting-System" -> "HIP"
        )

      override def genCorrelationId(): String = hipCorrelationId
    }

  val hipAuthToken = "Hip Test Token"
  val hipXReceipt = "Hip X Receipt Date"
  val hipCorrelationId = "Hip correlation Id"

  def stubEmpHeaders(mappingBuilder: MappingBuilder): MappingBuilder =
    mappingBuilder
      .withHeader(HeaderNames.authorisation, equalTo(s"Basic $hipAuthToken"))
      .withHeader("X-Receipt-Date", equalTo(hipXReceipt))
      .withHeader("X-Transmitting-System", equalTo("HIP"))

  override def stubSAIHeaders(mappingBuilder: MappingBuilder): MappingBuilder = mappingBuilder

  def fetchSAI(
    connector: IntegrationPlatformConnector,
    nino: Nino,
    interval: TaxYearInterval
  )(implicit request: RequestHeader, ec: ExecutionContext): Seq[IpSAIncome] = {
    implicit val hc: HeaderCarrier = HeaderCarrier()
    await(connector.fetchSelfAssessmentIncome(nino, interval))
  }

  "HipConnector when using correlationId" should {

    "extractCorrelationId returns correlationId header when correlationId is present" in new Setup {
      val request: FakeRequest[AnyContentAsEmpty.type] =
        FakeRequest().withHeaders("correlationId" -> "188e9400-b636-4a3b-80ba-230a8c72b92a")
      val result: Seq[(String, String)] = underTest.extractCorrelationId(request)
      result mustBe Seq("correlationId" -> "188e9400-b636-4a3b-80ba-230a8c72b92a")
    }

    "extractCorrelationId returns correlationId header with X-Correlation-ID value when correlationId is not present" in new Setup {
      val request: FakeRequest[AnyContentAsEmpty.type] =
        FakeRequest().withHeaders("X-Correlation-ID" -> "188e9400-b636-4a3b-80ba-230a8c72b92a")
      val result: Seq[(String, String)] = underTest.extractCorrelationId(request)
      result mustBe Seq("correlationId" -> "188e9400-b636-4a3b-80ba-230a8c72b92a")
    }

    "extractCorrelationId return a generated correlationId when correlationId and X-Correlation-ID is missing" in new Setup {
      val request = FakeRequest()
      val result: Seq[(String, String)] = underTest.extractCorrelationId(request)
      result mustBe Seq("correlationId" -> hipCorrelationId)
    }
  }
}
