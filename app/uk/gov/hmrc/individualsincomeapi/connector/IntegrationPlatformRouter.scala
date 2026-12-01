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

package uk.gov.hmrc.individualsincomeapi.connector

import play.api.mvc.RequestHeader
import uk.gov.hmrc.domain.Nino
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.individualsincomeapi.domain.TaxYearInterval
import uk.gov.hmrc.individualsincomeapi.domain.des.{IpEmployment, IpSAIncome}
import uk.gov.hmrc.individualsincomeapi.util.Interval
import uk.gov.hmrc.play.bootstrap.config.ServicesConfig

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class IntegrationPlatformRouter @Inject() (
  servicesConfig: ServicesConfig,
  desConnector: DesConnector,
  hipConnector: HipConnector
) {

  private def isHip6077Enabled: Boolean = servicesConfig.getBoolean("feature-toggle.hip.api-6077")

  def fetchEmployments(nino: Nino, interval: Interval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader,
    ec: ExecutionContext
  ): Future[Seq[IpEmployment]] =
    if (isHip6077Enabled)
      hipConnector.fetchEmployments(nino, interval)
    else
      desConnector.fetchEmployments(nino, interval)

  def fetchSelfAssessmentIncome(nino: Nino, taxYearInterval: TaxYearInterval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader,
    ec: ExecutionContext
  ): Future[Seq[IpSAIncome]] =
    if (isHip6077Enabled)
      hipConnector.fetchSelfAssessmentIncome(nino, taxYearInterval)
    else
      desConnector.fetchSelfAssessmentIncome(nino, taxYearInterval)
}
