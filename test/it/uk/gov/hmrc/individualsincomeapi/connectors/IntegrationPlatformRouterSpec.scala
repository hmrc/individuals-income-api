/*
 * Copyright 2026 HM Revenue & Customs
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

import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{reset, times, verify, when}
import org.scalatest.BeforeAndAfterEach
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import org.scalatestplus.mockito.MockitoSugar
import play.api.mvc.RequestHeader
import play.api.test.FakeRequest
import uk.gov.hmrc.domain.Nino
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.individualsincomeapi.connector.{DesConnector, HipConnector, IntegrationPlatformRouter}
import uk.gov.hmrc.individualsincomeapi.domain.{TaxYear, TaxYearInterval}
import uk.gov.hmrc.play.bootstrap.config.ServicesConfig
import unit.uk.gov.hmrc.individualsincomeapi.util.{TestDates, TestModels}

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

class IntegrationPlatformRouterSpec
    extends AnyWordSpec with Matchers with BeforeAndAfterEach with MockitoSugar with TestModels with TestDates {

  val mockServicesConfig: ServicesConfig = mock[ServicesConfig]
  val mockHipConnector: HipConnector = mock[HipConnector]
  val mockDesConnector: DesConnector = mock[DesConnector]

  given hc: HeaderCarrier = HeaderCarrier()
  given rqh: RequestHeader = FakeRequest()

  override def beforeEach(): Unit = {
    super.beforeEach()
    reset(mockServicesConfig)
  }

  "IntegrationPlatformRouter" must {

    val nino = Nino("NA000799C")
    val fromDate = "2016-01-01"
    val toDate = "2017-03-01"
    val empInterval = toInterval(fromDate, toDate)
    val saiInterval = TaxYearInterval(TaxYear("2015-16"), TaxYear("2016-17"))

    val ipRouter: IntegrationPlatformRouter =
      new IntegrationPlatformRouter(mockServicesConfig, mockDesConnector, mockHipConnector)

    def stubHipFlag(hipFlag: Boolean) =
      when(mockServicesConfig.getBoolean("feature-toggle.hip.api-6077")).thenReturn(hipFlag)

    "delegate to the DES connector when hip flag is false" should {

      "perform fetchEmployment" in {

        when(mockDesConnector.fetchEmployments(any(), any())(using any(), any(), any()))
          .thenReturn(Future.successful(Seq(ipEmployment)))

        ipRouter.fetchEmployments(nino, empInterval)
        verify(mockDesConnector, times(1)).fetchEmployments(nino, empInterval)
      }

      "perform fetchSelfAssessmentIncome" in {
        when(mockDesConnector.fetchSelfAssessmentIncome(any(), any())(using any(), any(), any()))
          .thenReturn(Future.successful(Seq(ipSAIncome)))

        ipRouter.fetchSelfAssessmentIncome(nino, saiInterval)
        verify(mockDesConnector, times(1)).fetchSelfAssessmentIncome(nino, saiInterval)
      }
    }

    "delegate to the HIP connector when hip flag is true" should {

      "perform fetchEmployment" in {
        stubHipFlag(true)
        when(mockHipConnector.fetchEmployments(any(), any())(using any(), any(), any()))
          .thenReturn(Future.successful(Seq(ipEmployment)))

        ipRouter.fetchEmployments(nino, empInterval)
        verify(mockHipConnector, times(1)).fetchEmployments(nino, empInterval)
      }

      "perform fetchSelfAssessmentIncome" in {
        stubHipFlag(true)
        when(mockHipConnector.fetchSelfAssessmentIncome(any(), any())(using any(), any(), any()))
          .thenReturn(Future.successful(Seq(ipSAIncome)))

        ipRouter.fetchSelfAssessmentIncome(nino, saiInterval)
        verify(mockHipConnector, times(1)).fetchSelfAssessmentIncome(nino, saiInterval)
      }
    }
  }
}
